package edu.sst.homerepairservicehub.repository;

import edu.sst.homerepairservicehub.entity.CustomerProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long> {

    Optional<CustomerProfile> findByEmailIgnoreCase(String email);

    @Query(
            value = "SELECT DISTINCT c FROM CustomerProfile c JOIN c.tags t WHERE LOWER(t) = LOWER(:tag)",
            countQuery = "SELECT COUNT(DISTINCT c) FROM CustomerProfile c JOIN c.tags t WHERE LOWER(t) = LOWER(:tag)"
    )
    Page<CustomerProfile> findDistinctByTag(@Param("tag") String tag, Pageable pageable);
}
