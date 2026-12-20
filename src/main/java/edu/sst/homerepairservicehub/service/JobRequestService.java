package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.workflow.JobRequestCreateRequest;
import edu.sst.homerepairservicehub.dto.workflow.JobRequestResponse;
import edu.sst.homerepairservicehub.entity.Booking;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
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
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class JobRequestService {

    private final RepairRequestRepository repairRequestRepository;
    private final UserAccountRepository userAccountRepository;
    private final BookingRepository bookingRepository;
    private final QuoteRepository quoteRepository;
    private final PhotoStorageService photoStorageService;

    public JobRequestService(
            RepairRequestRepository repairRequestRepository,
            UserAccountRepository userAccountRepository,
            BookingRepository bookingRepository,
            QuoteRepository quoteRepository,
            PhotoStorageService photoStorageService
    ) {
        this.repairRequestRepository = repairRequestRepository;
        this.userAccountRepository = userAccountRepository;
        this.bookingRepository = bookingRepository;
        this.quoteRepository = quoteRepository;
        this.photoStorageService = photoStorageService;
    }

    @Transactional
    public JobRequestResponse create(JobRequestCreateRequest dto, AuthenticatedUser user) {
        requireRole(user, UserRole.CUSTOMER, "Only customers can post repair requests");

        UserAccount account = userAccountRepository.findById(user.id())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User account not found"));

        CustomerProfile owner = account.getCustomerProfile();
        if (owner == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Customer profile is missing for this account");
        }

        RepairRequest request = new RepairRequest();
        request.setTitle(dto.title().trim());
        request.setDescription(dto.description().trim());
        request.setCategory(dto.category().trim());
        request.setArea(dto.area().trim());
        request.setExactAddress(dto.exactAddress().trim());
        request.setPreferredDate(dto.preferredDate());
        request.setTags(normalizeTags(dto.tags()));
        request.setStatus(RequestStatus.OPEN);
        request.setOwner(owner);
        request.setCustomer(account);

        RepairRequest saved = repairRequestRepository.save(request);
        return toResponse(saved, true);
    }

    @Transactional(readOnly = true)
    public List<JobRequestResponse> browseOpen(String category, String area, AuthenticatedUser user) {
        String normalizedCategory = blankToNull(category);
        String normalizedArea = blankToNull(area);

        return repairRequestRepository
                .searchByStatusAndFilters(RequestStatus.OPEN, normalizedCategory, normalizedArea)
                .stream()
                .map(r -> toResponse(r, isOwner(r, user)))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<JobRequestResponse> findMine(AuthenticatedUser user) {
        requireRole(user, UserRole.CUSTOMER, "Only customers have posted repair requests");
        return repairRequestRepository.findByCustomer_IdOrderByCreatedAtDesc(user.id())
                .stream()
                .map(r -> toResponse(r, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public JobRequestResponse findById(Long id, AuthenticatedUser user) {
        RepairRequest request = findWorkflowRequestOrThrow(id);
        boolean canSeeAddress = isOwner(request, user) || isBookedProvider(request.getId(), user);
        return toResponse(request, canSeeAddress);
    }

    @Transactional
    public JobRequestResponse cancel(Long id, AuthenticatedUser user) {
        RepairRequest request = repairRequestRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Repair request not found with id: " + id));

        if (!isOwner(request, user)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the requesting customer can cancel this job");
        }

        if (request.getStatus() != RequestStatus.OPEN) {
            throw new ApiException(HttpStatus.CONFLICT, "Only OPEN repair requests can be cancelled");
        }

        request.setStatus(RequestStatus.CANCELLED);

        List<Quote> pendingQuotes = quoteRepository.findByRequest_IdAndStatusAndIdNot(id, QuoteStatus.PENDING, -1L);
        for (Quote quote : pendingQuotes) {
            quote.setStatus(QuoteStatus.REJECTED);
        }

        return toResponse(repairRequestRepository.save(request), true);
    }

    @Transactional
    public JobRequestResponse uploadPhoto(Long id, MultipartFile file, AuthenticatedUser user) {
        RepairRequest request = findWorkflowRequestOrThrow(id);
        if (!isOwner(request, user)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only the requesting customer can upload a photo");
        }

        String storedFilename = photoStorageService.store(file);
        request.setPhotoFilename(storedFilename);
        return toResponse(repairRequestRepository.save(request), true);
    }

    @Transactional(readOnly = true)
    public PhotoPayload getPhoto(Long id) {
        RepairRequest request = findWorkflowRequestOrThrow(id);
        if (request.getPhotoFilename() == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "No photo uploaded for this repair request");
        }
        Resource resource = photoStorageService.load(request.getPhotoFilename());
        String contentType = photoStorageService.probeContentType(request.getPhotoFilename());
        return new PhotoPayload(resource, contentType, request.getPhotoFilename());
    }

    private RepairRequest findWorkflowRequestOrThrow(Long id) {
        RepairRequest request = repairRequestRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Repair request not found with id: " + id));
        if (request.getCustomer() == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Repair request not found with id: " + id);
        }
        return request;
    }

    private boolean isOwner(RepairRequest request, AuthenticatedUser user) {
        return user != null && request.getCustomer() != null && request.getCustomer().getId().equals(user.id());
    }

    private boolean isBookedProvider(Long requestId, AuthenticatedUser user) {
        if (user == null) {
            return false;
        }
        Optional<Booking> booking = bookingRepository.findByRequest_Id(requestId);
        return booking.isPresent() && booking.get().getProvider().getId().equals(user.id());
    }

    private JobRequestResponse toResponse(RepairRequest request, boolean includeExactAddress) {
        List<String> sortedTags = new ArrayList<>(request.getTags());
        sortedTags.sort(String.CASE_INSENSITIVE_ORDER);

        String photoUrl = request.getPhotoFilename() != null
                ? "/api/requests/" + request.getId() + "/photo"
                : null;

        return new JobRequestResponse(
                request.getId(),
                request.getTitle(),
                request.getDescription(),
                request.getCategory(),
                request.getArea(),
                includeExactAddress ? request.getExactAddress() : null,
                request.getPreferredDate(),
                photoUrl,
                request.getStatus(),
                sortedTags,
                request.getCustomer() != null ? request.getCustomer().getId() : null,
                request.getCustomer() != null ? request.getCustomer().getName() : request.getOwner().getName(),
                request.getCreatedAt(),
                request.getUpdatedAt()
        );
    }

    private void requireRole(AuthenticatedUser user, UserRole role, String message) {
        if (user.role() != role) {
            throw new ApiException(HttpStatus.FORBIDDEN, message);
        }
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private Set<String> normalizeTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return new LinkedHashSet<>();
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String tag : rawTags) {
            if (tag == null || tag.isBlank()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Tags must not be blank");
            }
            String trimmed = tag.trim();
            if (trimmed.length() > 60) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Tag must not exceed 60 characters");
            }
            unique.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
        }
        return new LinkedHashSet<>(unique.values());
    }

    public record PhotoPayload(Resource resource, String contentType, String filename) {
    }
}

