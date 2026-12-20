package edu.sst.homerepairservicehub.repository;

import edu.sst.homerepairservicehub.entity.Quote;
import edu.sst.homerepairservicehub.entity.QuoteStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QuoteRepository extends JpaRepository<Quote, Long> {

    List<Quote> findByRequest_IdOrderByPriceAscCreatedAtAsc(Long requestId);

    List<Quote> findByProvider_IdOrderByCreatedAtDesc(Long providerId);

    boolean existsByRequest_IdAndProvider_IdAndStatus(Long requestId, Long providerId, QuoteStatus status);

    List<Quote> findByRequest_IdAndStatusAndIdNot(Long requestId, QuoteStatus status, Long excludedQuoteId);
}

