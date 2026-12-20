package edu.sst.homerepairservicehub.controller;

import edu.sst.homerepairservicehub.dto.workflow.BookingResponse;
import edu.sst.homerepairservicehub.dto.workflow.QuoteCreateRequest;
import edu.sst.homerepairservicehub.dto.workflow.QuoteResponse;
import edu.sst.homerepairservicehub.security.AuthenticatedUser;
import edu.sst.homerepairservicehub.service.QuoteBookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class QuoteController {

    private final QuoteBookingService quoteBookingService;

    public QuoteController(QuoteBookingService quoteBookingService) {
        this.quoteBookingService = quoteBookingService;
    }

    @PostMapping("/api/requests/{requestId}/quotes")
    public ResponseEntity<QuoteResponse> submitQuote(
            @PathVariable Long requestId,
            @Valid @RequestBody QuoteCreateRequest request,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quoteBookingService.submitQuote(requestId, request, user));
    }

    @GetMapping("/api/requests/{requestId}/quotes")
    public ResponseEntity<List<QuoteResponse>> getQuotesForRequest(
            @PathVariable Long requestId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(quoteBookingService.getQuotesForRequest(requestId, user));
    }

    @GetMapping("/api/quotes/mine")
    public ResponseEntity<List<QuoteResponse>> getMyQuotes(
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(quoteBookingService.getMyQuotes(user));
    }

    @PostMapping("/api/quotes/{quoteId}/withdraw")
    public ResponseEntity<QuoteResponse> withdrawQuote(
            @PathVariable Long quoteId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(quoteBookingService.withdrawQuote(quoteId, user));
    }

    @PostMapping("/api/quotes/{quoteId}/accept")
    public ResponseEntity<BookingResponse> acceptQuote(
            @PathVariable Long quoteId,
            @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(quoteBookingService.acceptQuote(quoteId, user));
    }
}

