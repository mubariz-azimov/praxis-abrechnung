package de.praxis.claim.adapter.out.persistence;

import de.praxis.claim.domain.ClaimStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface ClaimJpaRepository extends JpaRepository<ClaimEntity, UUID> {

    // Step 1 of the N+1-safe page: only IDs, so LIMIT/OFFSET runs in the database.
    @Query(value = """
            select c.id from ClaimEntity c
            where (:practiceId is null or c.practiceId = :practiceId)
              and (:status is null or c.status = :status)
            order by c.createdAt desc, c.id
            """,
            countQuery = """
            select count(c) from ClaimEntity c
            where (:practiceId is null or c.practiceId = :practiceId)
              and (:status is null or c.status = :status)
            """)
    Page<UUID> findIds(@Param("practiceId") String practiceId, @Param("status") ClaimStatus status,
                       Pageable pageable);

    // Step 2 and 3: fetch both collections for exactly these IDs. Two queries, because fetching two
    // bags in one query is not allowed (and would multiply rows).
    @Query("select distinct c from ClaimEntity c left join fetch c.items where c.id in :ids")
    List<ClaimEntity> findWithItemsByIdIn(@Param("ids") Collection<UUID> ids);

    @Query("select distinct c from ClaimEntity c left join fetch c.history where c.id in :ids")
    List<ClaimEntity> findWithHistoryByIdIn(@Param("ids") Collection<UUID> ids);
}
