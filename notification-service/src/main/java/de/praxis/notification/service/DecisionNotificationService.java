package de.praxis.notification.service;

import de.praxis.notification.config.NotificationProperties;
import de.praxis.notification.messaging.ClaimDecidedMessage;
import de.praxis.notification.persistence.ProcessedEvent;
import de.praxis.notification.persistence.ProcessedEventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class DecisionNotificationService {

    private static final Logger log = LoggerFactory.getLogger(DecisionNotificationService.class);

    private final ProcessedEventRepository processedEvents;
    private final JavaMailSender mailSender;
    private final NotificationProperties properties;

    public DecisionNotificationService(ProcessedEventRepository processedEvents, JavaMailSender mailSender,
                                       NotificationProperties properties) {
        this.processedEvents = processedEvents;
        this.mailSender = mailSender;
        this.properties = properties;
    }

    /**
     * Idempotent consumer: the event ID is recorded in the same transaction. If the mail fails, the
     * transaction rolls back and the record is retried. A duplicate delivery finds the ID and does nothing.
     */
    @Transactional
    public void notifyPractice(ClaimDecidedMessage event) {
        if (processedEvents.existsById(event.eventId())) {
            log.info("Event {} already processed, ignoring duplicate", event.eventId());
            return;
        }
        processedEvents.saveAndFlush(new ProcessedEvent(event.eventId(), Instant.now()));
        mailSender.send(DecisionMail.compose(event.payload(), properties.mailFrom()));
        log.info("Sent {} mail for claim {}", event.payload().decision(), event.payload().claimId());
    }
}
