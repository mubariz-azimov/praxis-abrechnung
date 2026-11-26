package de.praxis.claim.adapter.out.persistence;

import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
import de.praxis.claim.application.port.in.ClaimQueryUseCase;
import de.praxis.claim.application.port.in.CreateClaimUseCase;
import de.praxis.claim.application.port.in.CreateClaimUseCase.CreateClaimCommand;
import de.praxis.claim.application.port.in.DecideClaimUseCase;
import de.praxis.claim.application.port.in.DecideClaimUseCase.DecideClaimCommand;
import de.praxis.claim.application.port.in.ManageItemsUseCase;
import de.praxis.claim.application.port.in.ManageItemsUseCase.AddItemCommand;
import de.praxis.claim.application.port.in.SubmitClaimUseCase;
import de.praxis.claim.application.port.in.SubmitClaimUseCase.SubmitClaimCommand;
import de.praxis.claim.application.port.out.CatalogRemotePort;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import de.praxis.claim.domain.ClaimStatus;
import de.praxis.claim.domain.Decision;
import de.praxis.claim.domain.TestClaims;
import de.praxis.claim.support.IntegrationTestcontainers;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static de.praxis.claim.domain.TestClaims.CODE_03000;
import static de.praxis.claim.domain.TestClaims.CODE_03230;
import static de.praxis.claim.domain.TestClaims.IN_Q4;
import static de.praxis.claim.domain.TestClaims.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@SpringBootTest(
        properties = {
                "spring.jpa.properties.hibernate.generate_statistics=true",
                // The statistics count every statement of the pool; keep the outbox relay quiet meanwhile.
                "claim.messaging.relay-interval=1h"})
@Import(IntegrationTestcontainers.class)
class ClaimPersistenceIntegrationTest {

    private static final Actor REVIEWER = new Actor("pruefer1", "pruefer1@example.invalid", ActorRole.REVIEWER);

    @Autowired
    private CreateClaimUseCase createClaim;
    @Autowired
    private ManageItemsUseCase manageItems;
    @Autowired
    private SubmitClaimUseCase submitClaim;
    @Autowired
    private DecideClaimUseCase decideClaim;
    @Autowired
    private ClaimQueryUseCase queries;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @MockitoBean
    private CatalogRemotePort catalog;

    @BeforeEach
    void catalogKnowsTheCodes() {
        given(catalog.findByCode(CODE_03000)).willReturn(Optional.of(entry(CODE_03000, 1234, 9)));
        given(catalog.findByCode(CODE_03230)).willReturn(Optional.of(entry(CODE_03230, 1450, 9)));
    }

    @Test
    void roundTripKeepsTheWholeAggregate() {
        Actor practice = newPractice();
        ClaimId id = submittedClaim(practice, 2);

        Claim loaded = queries.get(practice, id);

        assertThat(loaded.status()).isEqualTo(ClaimStatus.SUBMITTED);
        assertThat(loaded.items()).hasSize(2).allSatisfy(item -> assertThat(item.frozenPrice()).isNotNull());
        assertThat(loaded.history()).extracting(change -> change.to())
                .containsExactly(ClaimStatus.DRAFT, ClaimStatus.SUBMITTED);
    }

    @Test
    void repeatedSubmitWithSameKeyIsExecutedOnce() {
        Actor practice = newPractice();
        ClaimId id = draftWithItems(practice, 1);
        String key = "key-" + UUID.randomUUID();

        submitClaim.submit(new SubmitClaimCommand(practice, id, key));
        Claim replay = submitClaim.submit(new SubmitClaimCommand(practice, id, key));

        assertThat(replay.history()).hasSize(2);
    }

    @Test
    void tenConcurrentDecisionsOnlyOneWins() throws Exception {
        ClaimId id = submittedClaim(newPractice(), 1);
        int threads = 10;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        try (ExecutorService executor = Executors.newFixedThreadPool(threads)) {
            for (int i = 0; i < threads; i++) {
                results.add(executor.submit(() -> {
                    start.await();
                    try {
                        decideClaim.decide(new DecideClaimCommand(REVIEWER, id, Decision.APPROVED, null));
                        return true;
                    } catch (RuntimeException expected) { // 409: optimistic lock or already decided
                        return false;
                    }
                }));
            }
            start.countDown();
        }

        long successes = results.stream().filter(Futures::get).count();
        assertThat(successes).isEqualTo(1);
        assertThat(count("select count(*) from claim_status_history where claim_id = ?", id)).isEqualTo(3);
        assertThat(count("select count(*) from outbox_event where aggregate_id = ?", id.toString())).isEqualTo(1);
    }

    @Test
    void pageOfClaimsWithItemsNeedsFourStatementsRegardlessOfPageSize() {
        Actor practice = newPractice();
        for (int i = 0; i < 12; i++) {
            draftWithItems(practice, 3);
        }
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();

        var page = queries.list(practice, null, 0, 10);

        // count + page of IDs + items fetch + history fetch; no query per claim (N+1)
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(4);
        assertThat(page.totalElements()).isEqualTo(12);
        assertThat(page.content()).hasSize(10)
                .allSatisfy(claim -> {
                    assertThat(claim.items()).hasSize(3);
                    assertThat(claim.history()).hasSize(1);
                });
    }

    private Actor newPractice() {
        String id = "praxis-" + UUID.randomUUID();
        return new Actor(id, id + "@example.invalid", ActorRole.PRACTICE);
    }

    private ClaimId draftWithItems(Actor practice, int items) {
        Claim claim = createClaim.create(new CreateClaimCommand(practice, "2026-Q4", "PSN-4711-AB"));
        for (int i = 0; i < items; i++) {
            manageItems.addItem(new AddItemCommand(practice, claim.id(), i % 2 == 0 ? "03000" : "03230", 1,
                    IN_Q4.plusDays(i)));
        }
        return claim.id();
    }

    private ClaimId submittedClaim(Actor practice, int items) {
        ClaimId id = draftWithItems(practice, items);
        submitClaim.submit(new SubmitClaimCommand(practice, id, "key-" + UUID.randomUUID()));
        return id;
    }

    private long count(String sql, Object arg) {
        Object param = arg instanceof ClaimId claimId ? claimId.value() : arg;
        return jdbc.queryForObject(sql, Long.class, param);
    }

    /** Unchecked access to a future's result for use in streams. */
    private static final class Futures {
        static boolean get(Future<Boolean> future) {
            try {
                return future.get();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
