package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.RepairRequestCreateRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestPageResponse;
import edu.sst.homerepairservicehub.dto.RepairRequestPatchRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestReplaceRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.entity.RepairRequest;
import edu.sst.homerepairservicehub.exception.CustomerProfileNotFoundException;
import edu.sst.homerepairservicehub.exception.InvalidRequestException;
import edu.sst.homerepairservicehub.exception.RepairRequestNotFoundException;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class RepairRequestService {

    private static final int MAX_TAGS = 10;

    private final RepairRequestRepository repairRequestRepository;
    private final CustomerProfileRepository customerProfileRepository;

    public RepairRequestService(
            RepairRequestRepository repairRequestRepository,
            CustomerProfileRepository customerProfileRepository
    ) {
        this.repairRequestRepository = repairRequestRepository;
        this.customerProfileRepository = customerProfileRepository;
    }

    @Transactional
    public RepairRequestResponse create(RepairRequestCreateRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body is required");
        }

        String title = requireTrimmedLength(request.getTitle(), "title", 2, 100);
        String description = requireTrimmedLength(request.getDescription(), "description", 5, 1000);
        if (request.getTags() == null) {
            throw new InvalidRequestException("tags array is required");
        }
        Set<String> tags = normalizeTags(request.getTags());
        CustomerProfile owner = findOwnerOrThrow(request.getOwnerId());

        RepairRequest listing = new RepairRequest();
        listing.setTitle(title);
        listing.setDescription(description);
        listing.setTags(tags);
        listing.setOwner(owner);

        return toResponse(repairRequestRepository.save(listing));
    }

    @Transactional(readOnly = true)
    public RepairRequestPageResponse findAll(int page, int size) {
        Pageable pageable = buildPageable(page, size);
        return toPageResponse(repairRequestRepository.findAll(pageable));
    }

    @Transactional(readOnly = true)
    public RepairRequestResponse findById(Long id) {
        requirePositiveId(id, "id");
        return toResponse(findListingOrThrow(id));
    }

    @Transactional
    public RepairRequestResponse replace(Long id, RepairRequestReplaceRequest request) {
        requirePositiveId(id, "id");
        if (request == null) {
            throw new InvalidRequestException("Request body is required");
        }

        RepairRequest existing = findListingOrThrow(id);

        String title = requireTrimmedLength(request.getTitle(), "title", 2, 100);
        String description = requireTrimmedLength(request.getDescription(), "description", 5, 1000);
        if (request.getTags() == null) {
            throw new InvalidRequestException("tags array is required");
        }
        Set<String> tags = normalizeTags(request.getTags());
        CustomerProfile owner = findOwnerOrThrow(request.getOwnerId());

        existing.setTitle(title);
        existing.setDescription(description);
        existing.setTags(tags);
        existing.setOwner(owner);

        return toResponse(repairRequestRepository.save(existing));
    }

    @Transactional
    public RepairRequestResponse patch(Long id, RepairRequestPatchRequest request) {
        requirePositiveId(id, "id");
        if (request == null) {
            throw new InvalidRequestException("Request body is required");
        }

        // Validate every supplied field before mutating the entity so failed PATCH requests change nothing
        String newTitle = null;
        if (request.isTitleProvided()) {
            if (request.getTitle() == null) {
                throw new InvalidRequestException("title must not be null");
            }
            newTitle = requireTrimmedLength(request.getTitle(), "title", 2, 100);
        }

        String newDescription = null;
        if (request.isDescriptionProvided()) {
            if (request.getDescription() == null) {
                throw new InvalidRequestException("description must not be null");
            }
            newDescription = requireTrimmedLength(request.getDescription(), "description", 5, 1000);
        }

        Set<String> newTags = null;
        if (request.isTagsProvided()) {
            if (request.getTags() == null) {
                throw new InvalidRequestException("tags must not be null");
            }
            newTags = normalizeTags(request.getTags());
        }

        Long newOwnerId = null;
        if (request.isOwnerIdProvided()) {
            if (request.getOwnerId() == null) {
                throw new InvalidRequestException("ownerId must not be null");
            }
            requirePositiveId(request.getOwnerId(), "ownerId");
            newOwnerId = request.getOwnerId();
        }

        RepairRequest existing = findListingOrThrow(id);

        if (request.isOwnerIdProvided()) {
            existing.setOwner(findOwnerOrThrow(newOwnerId));
        }
        if (request.isTitleProvided()) {
            existing.setTitle(newTitle);
        }
        if (request.isDescriptionProvided()) {
            existing.setDescription(newDescription);
        }
        if (request.isTagsProvided()) {
            existing.setTags(newTags);
        }

        return toResponse(repairRequestRepository.save(existing));
    }

    @Transactional(readOnly = true)
    public RepairRequestPageResponse searchByTag(String tag, int page, int size) {
        String normalizedTag = requireTrimmedLength(tag, "tag", 1, 40);
        Pageable pageable = buildPageable(page, size);
        return toPageResponse(repairRequestRepository.findDistinctByTag(normalizedTag, pageable));
    }

    @Transactional(readOnly = true)
    public RepairRequestPageResponse findByOwnerId(Long ownerId, int page, int size) {
        requirePositiveId(ownerId, "ownerId");
        Pageable pageable = buildPageable(page, size);
        if (!customerProfileRepository.existsById(ownerId)) {
            throw new CustomerProfileNotFoundException("Customer profile not found with id: " + ownerId);
        }
        return toPageResponse(repairRequestRepository.findByOwner_Id(ownerId, pageable));
    }

    private RepairRequest findListingOrThrow(Long id) {
        return repairRequestRepository.findById(id)
                .orElseThrow(() -> new RepairRequestNotFoundException("Repair request not found with id: " + id));
    }

    private CustomerProfile findOwnerOrThrow(Long ownerId) {
        requirePositiveId(ownerId, "ownerId");
        return customerProfileRepository.findById(ownerId)
                .orElseThrow(() -> new CustomerProfileNotFoundException(
                        "Owner customer profile not found with id: " + ownerId));
    }

    private Pageable buildPageable(int page, int size) {
        if (page < 0) {
            throw new InvalidRequestException("page must be greater than or equal to 0");
        }
        if (size < 1 || size > 100) {
            throw new InvalidRequestException("size must be between 1 and 100");
        }
        return PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "id"));
    }

    private RepairRequestPageResponse toPageResponse(Page<RepairRequest> resultPage) {
        List<RepairRequestResponse> content = resultPage.getContent()
                .stream()
                .map(this::toResponse)
                .toList();
        boolean noMatches = resultPage.getTotalElements() == 0;
        return new RepairRequestPageResponse(
                content,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                noMatches || resultPage.isFirst(),
                noMatches || resultPage.isLast()
        );
    }

    private RepairRequestResponse toResponse(RepairRequest listing) {
        List<String> sortedTags = new ArrayList<>(listing.getTags());
        sortedTags.sort(String.CASE_INSENSITIVE_ORDER);
        return new RepairRequestResponse(
                listing.getId(),
                listing.getTitle(),
                listing.getDescription(),
                sortedTags,
                listing.getOwner().getId(),
                listing.getOwner().getName(),
                listing.getCreatedAt(),
                listing.getUpdatedAt()
        );
    }

    private void requirePositiveId(Long id, String fieldName) {
        if (id == null || id <= 0) {
            throw new InvalidRequestException(fieldName + " must be a positive integer");
        }
    }

    private String requireTrimmedLength(String value, String fieldName, int minLength, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(fieldName + " is required and must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() < minLength || trimmed.length() > maxLength) {
            throw new InvalidRequestException(
                    fieldName + " must be between " + minLength + " and " + maxLength + " characters");
        }
        return trimmed;
    }

    private Set<String> normalizeTags(List<String> rawTags) {
        if (rawTags.size() > MAX_TAGS) {
            throw new InvalidRequestException("tags must contain at most " + MAX_TAGS + " entries");
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String tag : rawTags) {
            String trimmed = requireTrimmedLength(tag, "tag", 1, 40);
            unique.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
        }
        return new LinkedHashSet<>(unique.values());
    }
}
