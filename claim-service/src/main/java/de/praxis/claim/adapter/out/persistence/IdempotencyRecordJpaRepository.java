package de.praxis.claim.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface IdempotencyRecordJpaRepository extends JpaRepository<IdempotencyRecordEntity, String> {
}
