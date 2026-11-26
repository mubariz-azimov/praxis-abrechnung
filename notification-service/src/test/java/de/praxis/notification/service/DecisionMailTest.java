package de.praxis.notification.service;

import de.praxis.notification.messaging.ClaimDecidedMessage;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DecisionMailTest {

    @Test
    void rejectionMailContainsReasonAndAmountButNoPatientData() {
        var payload = new ClaimDecidedMessage.Payload(UUID.randomUUID(), "praxis1", "praxis1@example.invalid",
                "REJECTED", "Diagnose fehlt", 2468);

        var mail = DecisionMail.compose(payload, "from@example.invalid");

        assertThat(mail.getTo()).containsExactly("praxis1@example.invalid");
        assertThat(mail.getSubject()).isEqualTo("Abrechnung abgelehnt");
        assertThat(mail.getText()).contains("24,68 €").contains("Begründung: Diagnose fehlt");
    }

    @Test
    void formatsEuroCents() {
        assertThat(DecisionMail.euro(5)).isEqualTo("0,05 €");
        assertThat(DecisionMail.euro(123456)).isEqualTo("1234,56 €");
    }
}
