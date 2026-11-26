package de.praxis.claim.adapter.out.persistence;

import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import de.praxis.claim.domain.ClaimItem;
import de.praxis.claim.domain.Money;
import de.praxis.claim.domain.PatientPseudonym;
import de.praxis.claim.domain.Quarter;
import de.praxis.claim.domain.ServiceCode;
import de.praxis.claim.domain.StatusChange;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Translates between the domain aggregate and the JPA entities (ADR-0002). */
@Component
class ClaimMapper {

    Claim toDomain(ClaimEntity entity) {
        List<ClaimItem> items = entity.getItems().stream()
                .map(item -> ClaimItem.reconstitute(item.getId(), new ServiceCode(item.getServiceCode()),
                        item.getQuantity(), item.getTreatmentDate(),
                        item.getFrozenPriceCents() == null ? null : Money.ofCents(item.getFrozenPriceCents())))
                .toList();
        List<StatusChange> history = entity.getHistory().stream()
                .map(change -> new StatusChange(change.getFromStatus(), change.getToStatus(),
                        change.getChangedBy(), change.getChangedAt(), change.getReason()))
                .toList();
        return Claim.reconstitute(new ClaimId(entity.getId()), entity.getPracticeId(), entity.getPracticeEmail(),
                new PatientPseudonym(entity.getPatientPseudonym()), Quarter.parse(entity.getQuarter()),
                entity.getStatus(), entity.getCreatedAt(), items, history, entity.getVersion());
    }

    ClaimEntity newEntity(Claim claim) {
        return new ClaimEntity(claim.id().value(), claim.practiceId(), claim.practiceEmail(),
                claim.patient().value(), claim.quarter().toString(), claim.createdAt());
    }

    /** Copies the aggregate's state onto a managed entity. History is append-only. */
    void copyState(Claim claim, ClaimEntity entity) {
        entity.setStatus(claim.status());
        syncItems(claim.items(), entity.getItems());
        appendNewHistory(claim.history(), entity.getHistory());
    }

    private static void syncItems(List<ClaimItem> items, List<ClaimItemEntity> entities) {
        Set<UUID> ids = items.stream().map(ClaimItem::id).collect(Collectors.toSet());
        entities.removeIf(entity -> !ids.contains(entity.getId()));
        Map<UUID, ClaimItemEntity> existing = entities.stream()
                .collect(Collectors.toMap(ClaimItemEntity::getId, Function.identity()));
        for (int position = 0; position < items.size(); position++) {
            ClaimItem item = items.get(position);
            ClaimItemEntity entity = existing.get(item.id());
            if (entity == null) {
                entity = new ClaimItemEntity(item.id(), item.code().value(), item.quantity(), item.treatmentDate());
                entities.add(entity);
            }
            entity.setFrozenPriceCents(item.frozenPrice() == null ? null : item.frozenPrice().cents());
            entity.setPosition(position);
        }
    }

    private static void appendNewHistory(List<StatusChange> history, List<StatusChangeEntity> entities) {
        history.stream().skip(entities.size())
                .map(change -> new StatusChangeEntity(UUID.randomUUID(), change.from(), change.to(),
                        change.changedBy(), change.changedAt(), change.reason()))
                .forEach(entities::add);
    }
}
