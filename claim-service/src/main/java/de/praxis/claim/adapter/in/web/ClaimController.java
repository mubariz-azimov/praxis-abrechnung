package de.praxis.claim.adapter.in.web;

import de.praxis.claim.application.port.in.Actor;
import de.praxis.claim.application.port.in.ClaimQueryUseCase;
import de.praxis.claim.application.port.in.CreateClaimUseCase;
import de.praxis.claim.application.port.in.CreateClaimUseCase.CreateClaimCommand;
import de.praxis.claim.application.port.in.DecideClaimUseCase;
import de.praxis.claim.application.port.in.DecideClaimUseCase.DecideClaimCommand;
import de.praxis.claim.application.port.in.ManageItemsUseCase;
import de.praxis.claim.application.port.in.ManageItemsUseCase.AddItemCommand;
import de.praxis.claim.application.port.in.ManageItemsUseCase.RemoveItemCommand;
import de.praxis.claim.application.port.in.SubmitClaimUseCase;
import de.praxis.claim.application.port.in.SubmitClaimUseCase.SubmitClaimCommand;
import de.praxis.claim.domain.Claim;
import de.praxis.claim.domain.ClaimId;
import de.praxis.claim.domain.ClaimStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

/** Translates HTTP into use case calls. No business logic here. */
@RestController
@RequestMapping("/api/claims")
public class ClaimController {

    private final CreateClaimUseCase createClaim;
    private final ManageItemsUseCase manageItems;
    private final SubmitClaimUseCase submitClaim;
    private final DecideClaimUseCase decideClaim;
    private final ClaimQueryUseCase queries;
    private final CurrentActorResolver actorResolver;

    public ClaimController(CreateClaimUseCase createClaim, ManageItemsUseCase manageItems,
                           SubmitClaimUseCase submitClaim, DecideClaimUseCase decideClaim,
                           ClaimQueryUseCase queries, CurrentActorResolver actorResolver) {
        this.createClaim = createClaim;
        this.manageItems = manageItems;
        this.submitClaim = submitClaim;
        this.decideClaim = decideClaim;
        this.queries = queries;
        this.actorResolver = actorResolver;
    }

    @PostMapping
    public ResponseEntity<ClaimResponse> create(@Valid @RequestBody CreateClaimRequest request,
                                                @AuthenticationPrincipal Jwt jwt) {
        Claim claim = createClaim.create(
                new CreateClaimCommand(actor(jwt), request.quarter(), request.patientPseudonym()));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(claim.id().value()).toUri();
        return ResponseEntity.created(location).body(ClaimResponse.from(claim));
    }

    @GetMapping
    public PageResponse<ClaimResponse> list(@RequestParam(required = false) ClaimStatus status,
                                            @RequestParam(defaultValue = "0") @Min(0) int page,
                                            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
                                            @AuthenticationPrincipal Jwt jwt) {
        return PageResponse.from(queries.list(actor(jwt), status, page, size), ClaimResponse::from);
    }

    @GetMapping("/{id}")
    public ClaimResponse get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return ClaimResponse.from(queries.get(actor(jwt), new ClaimId(id)));
    }

    @PostMapping("/{id}/items")
    public ResponseEntity<ClaimResponse> addItem(@PathVariable UUID id, @Valid @RequestBody AddItemRequest request,
                                                 @AuthenticationPrincipal Jwt jwt) {
        Claim claim = manageItems.addItem(new AddItemCommand(actor(jwt), new ClaimId(id), request.serviceCode(),
                request.quantity(), request.treatmentDate()));
        return ResponseEntity.status(HttpStatus.CREATED).body(ClaimResponse.from(claim));
    }

    @DeleteMapping("/{id}/items/{itemId}")
    public ClaimResponse removeItem(@PathVariable UUID id, @PathVariable UUID itemId, @AuthenticationPrincipal Jwt jwt) {
        return ClaimResponse.from(manageItems.removeItem(new RemoveItemCommand(actor(jwt), new ClaimId(id), itemId)));
    }

    @PostMapping("/{id}/submit")
    public ClaimResponse submit(@PathVariable UUID id,
                                @RequestHeader("Idempotency-Key") @Size(min = 8, max = 100) String idempotencyKey,
                                @AuthenticationPrincipal Jwt jwt) {
        return ClaimResponse.from(submitClaim.submit(new SubmitClaimCommand(actor(jwt), new ClaimId(id),
                idempotencyKey)));
    }

    @PostMapping("/{id}/decision")
    public ClaimResponse decide(@PathVariable UUID id, @Valid @RequestBody DecisionRequest request,
                                @AuthenticationPrincipal Jwt jwt) {
        return ClaimResponse.from(decideClaim.decide(new DecideClaimCommand(actor(jwt), new ClaimId(id),
                request.decision(), request.reason())));
    }

    private Actor actor(Jwt jwt) {
        return actorResolver.resolve(jwt);
    }
}
