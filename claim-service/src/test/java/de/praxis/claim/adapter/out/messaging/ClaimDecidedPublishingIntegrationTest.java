package de.praxis.claim.adapter.out.messaging;

import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ActorRole;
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
import de.praxis.claim.domain.Decision;
import de.praxis.claim.support.IntegrationTestcontainers;
import de.praxis.claim.support.KafkaTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Optional;
import java.util.UUID;

import static de.praxis.claim.domain.TestClaims.CODE_03000;
import static de.praxis.claim.domain.TestClaims.IN_Q4;
import static de.praxis.claim.domain.TestClaims.entry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(IntegrationTestcontainers.class)
class ClaimDecidedPublishingIntegrationTest {

    @Autowired
    private CreateClaimUseCase createClaim;
    @Autowired
    private ManageItemsUseCase manageItems;
    @Autowired
    private SubmitClaimUseCase submitClaim;
    @Autowired
    private DecideClaimUseCase decideClaim;
    @Autowired
    private KafkaAdmin kafkaAdmin;
    @Autowired
    private JsonMapper jsonMapper;

    @MockitoBean
    private CatalogRemotePort catalog;

    @Test
    void decisionTravelsFromOutboxToKafkaKeyedByClaimId() {
        given(catalog.findByCode(CODE_03000)).willReturn(Optional.of(entry(CODE_03000, 1234, 9)));
        Actor practice = new Actor("praxis-" + UUID.randomUUID(), "praxis@example.invalid", ActorRole.PRACTICE);
        Claim claim = createClaim.create(new CreateClaimCommand(practice, "2026-Q4", "PSN-4711-AB"));
        manageItems.addItem(new AddItemCommand(practice, claim.id(), "03000", 1, IN_Q4));
        submitClaim.submit(new SubmitClaimCommand(practice, claim.id(), "key-" + UUID.randomUUID()));

        decideClaim.decide(new DecideClaimCommand(new Actor("pruefer1", "p@example.invalid", ActorRole.REVIEWER),
                claim.id(), Decision.REJECTED, "Begründung fehlt"));

        var record = KafkaTestSupport.awaitRecord(kafkaAdmin, "claim.decided",
                r -> claim.id().toString().equals(r.key()));
        JsonNode envelope = jsonMapper.readTree(record.value());
        assertThat(envelope.get("eventType").asString()).isEqualTo("ClaimDecided");
        assertThat(envelope.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(envelope.get("payload").get("decision").asString()).isEqualTo("REJECTED");
        assertThat(envelope.get("payload").get("practiceEmail").asString()).isEqualTo("praxis@example.invalid");
        assertThat(envelope.get("payload").get("totalAmountCents").asLong()).isEqualTo(1234);
    }
}
