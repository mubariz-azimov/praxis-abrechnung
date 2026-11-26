package de.praxis.notification.messaging;

import de.praxis.notification.service.DecisionNotificationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
class ClaimDecidedListener {

    private final DecisionNotificationService notificationService;
    private final JsonMapper jsonMapper;

    ClaimDecidedListener(DecisionNotificationService notificationService, JsonMapper jsonMapper) {
        this.notificationService = notificationService;
        this.jsonMapper = jsonMapper;
    }

    @KafkaListener(topics = "${notification.claim-decided-topic}", groupId = "notification-service")
    void onMessage(String message) {
        ClaimDecidedMessage event = jsonMapper.readValue(message, ClaimDecidedMessage.class);
        if (event.eventId() == null || event.payload() == null || event.payload().practiceEmail() == null) {
            throw new InvalidMessageException("ClaimDecided without eventId, payload or practiceEmail");
        }
        notificationService.notifyPractice(event);
    }
}
