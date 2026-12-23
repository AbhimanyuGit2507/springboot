package edu.sst.homerepairservicehub.repository;

import edu.sst.homerepairservicehub.entity.RepairRequest;
import edu.sst.homerepairservicehub.entity.RequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RepairRequestRepository extends JpaRepository<RepairRequest, Long> {

    @Query(
            value = "SELECT DISTINCT r FROM RepairRequest r JOIN r.tags t WHERE LOWER(t) = LOWER(:tag)",
            countQuery = "SELECT COUNT(DISTINCT r) FROM RepairRequest r JOIN r.tags t WHERE LOWER(t) = LOWER(:tag)"
    )
    Page<RepairRequest> findDistinctByTag(@Param("tag") String tag, Pageable pageable);

    Page<RepairRequest> findByOwner_Id(Long ownerId, Pageable pageable);

    List<RepairRequest> findByCustomer_IdOrderByCreatedAtDesc(Long customerId);

    @Query("SELECT r FROM RepairRequest r " +
           "WHERE r.status = :status " +
           "AND r.customer IS NOT NULL " +
           "AND (:category IS NULL OR LOWER(r.category) = LOWER(:category)) " +
           "AND (:area IS NULL OR LOWER(r.area) = LOWER(:area)) " +
           "ORDER BY r.createdAt DESC")
    List<RepairRequest> searchByStatusAndFilters(
            @Param("status") RequestStatus status,
            @Param("category") String category,
            @Param("area") String area
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RepairRequest r WHERE r.id = :id")
    Optional<RepairRequest> findByIdForUpdate(@Param("id") Long id);
}
