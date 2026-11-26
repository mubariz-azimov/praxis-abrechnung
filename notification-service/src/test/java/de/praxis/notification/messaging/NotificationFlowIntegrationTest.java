package de.praxis.notification.messaging;

import de.praxis.notification.persistence.DeadLetterEvent;
import de.praxis.notification.persistence.DeadLetterEventRepository;
import de.praxis.notification.persistence.ProcessedEventRepository;
import de.praxis.notification.support.IntegrationTestcontainers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {"notification.retry.initial-interval=50ms", "management.health.mail.enabled=false"})
@Import(IntegrationTestcontainers.class)
class NotificationFlowIntegrationTest {

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;
    @Autowired
    private ProcessedEventRepository processedEvents;
    @Autowired
    private DeadLetterEventRepository deadLetters;

    @MockitoBean
    private JavaMailSender mailSender;

    @BeforeEach
    void resetMailSender() {
        reset(mailSender);
    }

    @Test
    void duplicateEventSendsExactlyOneMail() throws Exception {
        UUID eventId = UUID.randomUUID();
        String email = "dup-" + eventId + "@example.invalid";
        String event = claimDecided(eventId, email);

        send("claim-1", event);
        send("claim-1", event);

        await().atMost(Duration.ofSeconds(20)).until(() -> processedEvents.existsById(eventId));
        verify(mailSender, after(2000).times(1)).send(argThat((SimpleMailMessage mail) ->
                mail.getTo()[0].equals(email)));
    }

    @Test
    void poisonMessageGoesStraightToDeadLetterTopic() throws Exception {
        String key = "poison-" + UUID.randomUUID();

        send(key, "this is not json");

        DeadLetterEvent stored = awaitDeadLetter(key);
        assertThat(stored.getAttempts()).isEqualTo(1);
        assertThat(stored.getPayload()).isEqualTo("this is not json");
        assertThat(stored.getError()).isNotBlank();
    }

    @Test
    void mailOutageIsRetriedWithBackoffThenDeadLettered() throws Exception {
        String key = "mail-down-" + UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        doThrow(new MailSendException("SMTP down")).when(mailSender).send(any(SimpleMailMessage.class));

        send(key, claimDecided(eventId, "down@example.invalid"));

        DeadLetterEvent stored = awaitDeadLetter(key);
        assertThat(stored.getAttempts()).isEqualTo(4); // 1 attempt + 3 retries
        assertThat(stored.getError()).contains("SMTP down");
        verify(mailSender, timeout(1000).times(4)).send(any(SimpleMailMessage.class));
        assertThat(processedEvents.existsById(eventId)).isFalse(); // rolled back with the failed mail
    }

    private DeadLetterEvent awaitDeadLetter(String key) {
        return await().atMost(Duration.ofSeconds(30)).until(
                () -> deadLetters.findAll().stream().filter(d -> key.equals(d.getMessageKey())).findFirst(),
                java.util.Optional::isPresent).orElseThrow();
    }

    private void send(String key, String value) throws Exception {
        kafkaTemplate.send("claim.decided", key, value).get();
    }

    /** Contains an unknown field to show the tolerant reader. */
    private static String claimDecided(UUID eventId, String email) {
        return """
                {"eventId": "%s", "eventType": "ClaimDecided", "schemaVersion": 1,
                 "occurredAt": "2026-11-26T10:00:00Z",
                 "payload": {"claimId": "%s", "practiceId": "praxis1", "practiceEmail": "%s",
                             "decision": "APPROVED", "reason": null, "totalAmountCents": 1234,
                             "decidedAt": "2026-11-26T10:00:00Z", "futureField": 42}}
                """.formatted(eventId, UUID.randomUUID(), email);
    }
}
