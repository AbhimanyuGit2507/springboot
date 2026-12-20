package edu.sst.homerepairservicehub.repository;

import edu.sst.homerepairservicehub.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    Optional<Booking> findByRequest_Id(Long requestId);

    boolean existsByRequest_Id(Long requestId);

    List<Booking> findByCustomer_IdOrderByCreatedAtDesc(Long customerId);

    List<Booking> findByProvider_IdOrderByCreatedAtDesc(Long providerId);
}

