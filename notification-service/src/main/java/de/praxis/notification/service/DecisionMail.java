package de.praxis.notification.service;

import de.praxis.notification.messaging.ClaimDecidedMessage;
import org.springframework.mail.SimpleMailMessage;

/** Builds the decision mail. Contains no patient data (NFR-07). */
final class DecisionMail {

    private DecisionMail() {
    }

    static SimpleMailMessage compose(ClaimDecidedMessage.Payload decision, String from) {
        boolean approved = "APPROVED".equals(decision.decision());
        var mail = new SimpleMailMessage();
        mail.setFrom(from);
        mail.setTo(decision.practiceEmail());
        mail.setSubject(approved ? "Abrechnung freigegeben" : "Abrechnung abgelehnt");
        StringBuilder text = new StringBuilder()
                .append("Ihre Abrechnung ").append(decision.claimId())
                .append(approved ? " wurde freigegeben." : " wurde abgelehnt.").append('\n')
                .append("Gesamtbetrag: ").append(euro(decision.totalAmountCents())).append('\n');
        if (!approved && decision.reason() != null) {
            text.append("Begründung: ").append(decision.reason()).append('\n');
        }
        mail.setText(text.toString());
        return mail;
    }

    static String euro(long cents) {
        return "%d,%02d €".formatted(cents / 100, cents % 100);
    }
}
