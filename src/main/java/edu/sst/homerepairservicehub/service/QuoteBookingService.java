package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.workflow.BookingResponse;
import edu.sst.homerepairservicehub.dto.workflow.BookingStatusUpdateRequest;
import edu.sst.homerepairservicehub.dto.workflow.QuoteCreateRequest;
import edu.sst.homerepairservicehub.dto.workflow.QuoteResponse;
import edu.sst.homerepairservicehub.entity.Booking;
import edu.sst.homerepairservicehub.entity.BookingStatus;
import edu.sst.homerepairservicehub.entity.NotificationType;
import edu.sst.homerepairservicehub.entity.Quote;
import edu.sst.homerepairservicehub.entity.QuoteStatus;
import edu.sst.homerepairservicehub.entity.RepairRequest;
import edu.sst.homerepairservicehub.entity.RequestStatus;
import edu.sst.homerepairservicehub.entity.UserAccount;
import edu.sst.homerepairservicehub.entity.UserRole;
import edu.sst.homerepairservicehub.exception.ApiException;
import edu.sst.homerepairservicehub.repository.BookingRepository;
import edu.sst.homerepairservicehub.repository.QuoteRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import edu.sst.homerepairservicehub.repository.UserAccountRepository;
import edu.sst.homerepairservicehub.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class QuoteBookingService {

    private final RepairRequestRepository repairRequestRepository;
    private final QuoteRepository quoteRepository;
    private final BookingRepository bookingRepository;
    private final UserAccountRepository userAccountRepository;
    private final NotificationService notificationService;

    public QuoteBookingService(
            RepairRequestRepository repairRequestRepository,
            QuoteRepository quoteRepository,
            BookingRepository bookingRepository,
            UserAccountRepository userAccountRepository,
            NotificationService notificationService
    ) {
        this.repairRequestRepository = repairRequestRepository;
        this.quoteRepository = quoteRepository;
        this.bookingRepository = bookingRepository;
        this.userAccountRepository = userAccountRepository;
        this.notificationService = notificationService;
    }

    @Transactional
    public QuoteResponse submitQuote(Long requestId, QuoteCreateRequest dto, AuthenticatedUser user) {
        if (user.role() != UserRole.PROVIDER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only providers can submit quotes");
        }

        // Lock request row so concurrent quote submissions cannot race against booking or duplicates
        RepairRequest request = repairRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Repair request not found with id: " + requestId));

        if (request.getCustomer() == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Repair request not found with id: " + requestId);
        }

        if (request.getStatus() != RequestStatus.OPEN) {
            throw new ApiException(HttpStatus.CONFLICT, "Quotes can only be submitted for OPEN repair requests");
        }

        if (quoteRepository.existsByRequest_IdAndProvider_IdAndStatus(requestId, user.id(), QuoteStatus.PENDING)) {
            throw new ApiException(HttpStatus.CONFLICT, "You already have an active quote on this request");
        }

        UserAccount provider = userAccountRepository.findById(user.id())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Provider account not found"));

        Quote quote = new Quote();
        quote.setRequest(request);
        quote.setProvider(provider);
        quote.setPrice(dto.price());
        quote.setProposedDate(dto.proposedDate());
        quote.setNotes(dto.notes() != null ? dto.notes().trim() : null);
        quote.setStatus(QuoteStatus.PENDING);

        return toQuoteResponse(quoteRepository.save(quote));
    }

    @Transactional(readOnly = true)
    public List<QuoteResponse> getQuotesForRequest(Long requestId, AuthenticatedUser user) {
        RepairRequest request = repairRequestRepository.findById(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Repair request not found with id: " + requestId));

        if (request.getCustomer() == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Repair request not found with id: " + requestId);
        }

        List<Quote> quotes = quoteRepository.findByRequest_IdOrderByPriceAscCreatedAtAsc(requestId);
        if (request.getCustomer().getId().equals(user.id())) {
            return quotes.stream().map(this::toQuoteResponse).toList();
        }

        if (user.role() == UserRole.PROVIDER) {
            return quotes.stream()
                    .filter(q -> q.getProvider().getId().equals(user.id()))
                    .map(this::toQuoteResponse)
                    .toList();
        }

        throw new ApiException(HttpStatus.FORBIDDEN, "You can only compare quotes on your own repair request");
    }

    @Transactional(readOnly = true)
    public List<QuoteResponse> getMyQuotes(AuthenticatedUser user) {
        if (user.role() != UserRole.PROVIDER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only providers have submitted quotes");
        }
        return quoteRepository.findByProvider_IdOrderByCreatedAtDesc(user.id())
                .stream()
                .map(this::toQuoteResponse)
                .toList();
    }

    @Transactional
    public QuoteResponse withdrawQuote(Long quoteId, AuthenticatedUser user) {
        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Quote not found with id: " + quoteId));

        if (!quote.getProvider().getId().equals(user.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the submitting provider can withdraw this quote");
        }

        if (quote.getStatus() != QuoteStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Only PENDING quotes can be withdrawn");
        }

        quote.setStatus(QuoteStatus.WITHDRAWN);
        return toQuoteResponse(quoteRepository.save(quote));
    }

    /**
     * Atomically accepts a quote inside a single transaction guarded by a
     * pessimistic row lock on RepairRequest and a unique constraint on Booking.request_id.
     */
    @Transactional
    public BookingResponse acceptQuote(Long quoteId, AuthenticatedUser user) {
        Quote quoteLookup = quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Quote not found with id: " + quoteId));

        Long requestId = quoteLookup.getRequest().getId();

        // Serialize concurrent acceptances for the same repair request
        RepairRequest request = repairRequestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Repair request not found with id: " + requestId));

        if (request.getCustomer() == null || !request.getCustomer().getId().equals(user.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the owning customer can accept a quote");
        }

        if (request.getStatus() != RequestStatus.OPEN || bookingRepository.existsByRequest_Id(requestId)) {
            throw new ApiException(HttpStatus.CONFLICT, "This repair request is already booked or closed");
        }

        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Quote not found with id: " + quoteId));

        if (quote.getStatus() != QuoteStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Only an active PENDING quote can be accepted");
        }

        quote.setStatus(QuoteStatus.ACCEPTED);
        quoteRepository.save(quote);

        List<Quote> competingQuotes = quoteRepository.findByRequest_IdAndStatusAndIdNot(
                requestId, QuoteStatus.PENDING, quote.getId());
        for (Quote competing : competingQuotes) {
            competing.setStatus(QuoteStatus.REJECTED);
        }
        quoteRepository.saveAll(competingQuotes);

        request.setStatus(RequestStatus.BOOKED);
        repairRequestRepository.save(request);

        Booking booking = new Booking();
        booking.setRequest(request);
        booking.setQuote(quote);
        booking.setCustomer(request.getCustomer());
        booking.setProvider(quote.getProvider());
        booking.setAgreedPrice(quote.getPrice());
        booking.setAgreedDate(quote.getProposedDate());
        booking.setStatus(BookingStatus.SCHEDULED);

        Booking savedBooking = bookingRepository.saveAndFlush(booking);

        notificationService.createNotification(
                quote.getProvider(),
                NotificationType.QUOTE_ACCEPTED,
                "Your quote of " + quote.getPrice() + " for \"" + request.getTitle() + "\" was accepted.",
                savedBooking.getId()
        );

        return toBookingResponse(savedBooking);
    }

    @Transactional(readOnly = true)
    public List<BookingResponse> getMyBookings(AuthenticatedUser user) {
        List<Booking> bookings = user.role() == UserRole.CUSTOMER
                ? bookingRepository.findByCustomer_IdOrderByCreatedAtDesc(user.id())
                : bookingRepository.findByProvider_IdOrderByCreatedAtDesc(user.id());
        return bookings.stream().map(this::toBookingResponse).toList();
    }

    @Transactional(readOnly = true)
    public BookingResponse getBookingById(Long bookingId, AuthenticatedUser user) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found with id: " + bookingId));

        boolean isParticipant = booking.getCustomer().getId().equals(user.id())
                || booking.getProvider().getId().equals(user.id());

        if (!isParticipant) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You do not have access to this booking");
        }

        return toBookingResponse(booking);
    }

    @Transactional
    public BookingResponse updateBookingStatus(
            Long bookingId,
            BookingStatusUpdateRequest dto,
            AuthenticatedUser user
    ) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found with id: " + bookingId));

        if (!booking.getProvider().getId().equals(user.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the booked provider can update job status");
        }

        BookingStatus current = booking.getStatus();
        BookingStatus next = dto.status();

        boolean validTransition = (current == BookingStatus.SCHEDULED && next == BookingStatus.IN_PROGRESS)
                || (current == BookingStatus.IN_PROGRESS && next == BookingStatus.COMPLETED);

        if (!validTransition) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Invalid booking status transition: " + current + " -> " + next
            );
        }

        booking.setStatus(next);
        Booking saved = bookingRepository.save(booking);

        notificationService.createNotification(
                booking.getCustomer(),
                NotificationType.BOOKING_STATUS_CHANGED,
                "Booking for \"" + booking.getRequest().getTitle() + "\" moved to " + next + ".",
                saved.getId()
        );

        return toBookingResponse(saved);
    }

    private QuoteResponse toQuoteResponse(Quote q) {
        return new QuoteResponse(
                q.getId(),
                q.getRequest().getId(),
                q.getRequest().getTitle(),
                q.getProvider().getId(),
                q.getProvider().getName(),
                q.getPrice(),
                q.getProposedDate(),
                q.getNotes(),
                q.getStatus(),
                q.getCreatedAt(),
                q.getUpdatedAt()
        );
    }

    private BookingResponse toBookingResponse(Booking b) {
        return new BookingResponse(
                b.getId(),
                b.getRequest().getId(),
                b.getRequest().getTitle(),
                b.getQuote().getId(),
                b.getCustomer().getId(),
                b.getCustomer().getName(),
                b.getProvider().getId(),
                b.getProvider().getName(),
                b.getAgreedPrice(),
                b.getAgreedDate(),
                b.getRequest().getExactAddress(),
                b.getStatus(),
                b.getCreatedAt(),
                b.getUpdatedAt()
        );
    }
}

