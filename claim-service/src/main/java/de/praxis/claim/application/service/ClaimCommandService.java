package de.praxis.claim.application.service;

import de.praxis.claim.application.port.in.CreateClaimUseCase;
import de.praxis.claim.application.port.in.DecideClaimUseCase;
import de.praxis.claim.application.port.in.ManageItemsUseCase;
import de.praxis.claim.application.port.out.ClaimEventPublisher;
import de.praxis.claim.application.port.out.ClaimRepository;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.Decision;
import de.praxis.claim.domain.PatientPseudonym;
import de.praxis.claim.domain.Quarter;
import de.praxis.claim.domain.ServiceCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@Transactional
class ClaimCommandService implements CreateClaimUseCase, ManageItemsUseCase, DecideClaimUseCase {

    private final ClaimRepository repository;
    private final ClaimLoader loader;
    private final ClaimEventPublisher eventPublisher;
    private final Clock clock;

    ClaimCommandService(ClaimRepository repository, ClaimLoader loader, ClaimEventPublisher eventPublisher,
                        Clock clock) {
        this.repository = repository;
        this.loader = loader;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Override
    public Claim create(CreateClaimCommand command) {
        Claim claim = Claim.create(command.actor().id(), command.actor().email(),
                new PatientPseudonym(command.patientPseudonym()), Quarter.parse(command.quarter()), clock.instant());
        return repository.save(claim);
    }

    @Override
    public Claim addItem(AddItemCommand command) {
        Claim claim = loader.loadVisibleTo(command.actor(), command.claimId());
        claim.addItem(new ServiceCode(command.serviceCode()), command.quantity(), command.treatmentDate());
        return repository.save(claim);
    }

    @Override
    public Claim removeItem(RemoveItemCommand command) {
        Claim claim = loader.loadVisibleTo(command.actor(), command.claimId());
        claim.removeItem(command.itemId());
        return repository.save(claim);
    }

    /** State change and event are written in the same transaction (outbox, ADR-0003). */
    @Override
    public Claim decide(DecideClaimCommand command) {
        Claim claim = loader.loadVisibleTo(command.actor(), command.claimId());
        if (command.decision() == Decision.APPROVED) {
            claim.approve(command.actor().id(), clock.instant());
        } else {
            claim.reject(command.actor().id(), command.reason(), clock.instant());
        }
        Claim saved = repository.save(claim);
        claim.pullEvents().forEach(eventPublisher::publish);
        return saved;
    }
}
