package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.RepairRequestCreateRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestPatchRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestReplaceRequest;
import edu.sst.homerepairservicehub.dto.RepairRequestResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.entity.RepairRequest;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.RepairRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class RepairRequestService {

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
            throw badRequest("Request body is required");
        }

        String title = requireText(request.getTitle(), "title", 150);
        String description = requireText(request.getDescription(), "description", 2000);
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
    public List<RepairRequestResponse> findAll() {
        return repairRequestRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public RepairRequestResponse findById(Long id) {
        return toResponse(findListingOrThrow(id));
    }

    @Transactional
    public RepairRequestResponse replace(Long id, RepairRequestReplaceRequest request) {
        if (request == null) {
            throw badRequest("Request body is required");
        }

        RepairRequest existing = findListingOrThrow(id);

        String title = requireText(request.getTitle(), "title", 150);
        String description = requireText(request.getDescription(), "description", 2000);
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
        if (request == null) {
            throw badRequest("Request body is required");
        }

        RepairRequest existing = findListingOrThrow(id);

        if (request.getTitle() != null) {
            existing.setTitle(requireText(request.getTitle(), "title", 150));
        }

        if (request.getDescription() != null) {
            existing.setDescription(requireText(request.getDescription(), "description", 2000));
        }

        if (request.getTags() != null) {
            existing.setTags(normalizeTags(request.getTags()));
        }

        if (request.getOwnerId() != null) {
            existing.setOwner(findOwnerOrThrow(request.getOwnerId()));
        }

        return toResponse(repairRequestRepository.save(existing));
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> searchByTag(String tag) {
        String normalizedTag = requireText(tag, "tag", 60);
        return repairRequestRepository.findDistinctByTag(normalizedTag)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RepairRequestResponse> findByOwnerId(Long ownerId) {
        if (!customerProfileRepository.existsById(ownerId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Customer profile not found with id: " + ownerId);
        }
        return repairRequestRepository.findByOwner_Id(ownerId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private RepairRequest findListingOrThrow(Long id) {
        return repairRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Repair request not found with id: " + id));
    }

    private CustomerProfile findOwnerOrThrow(Long ownerId) {
        if (ownerId == null) {
            throw badRequest("ownerId is required");
        }
        return customerProfileRepository.findById(ownerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Owner customer profile not found with id: " + ownerId));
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

    private String requireText(String value, String fieldName, int maxLength) {
        if (value == null || value.isBlank()) {
            throw badRequest(fieldName + " is required and must not be blank");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw badRequest(fieldName + " must not exceed " + maxLength + " characters");
        }
        return trimmed;
    }

    private Set<String> normalizeTags(List<String> rawTags) {
        if (rawTags == null || rawTags.isEmpty()) {
            return new LinkedHashSet<>();
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String tag : rawTags) {
            String trimmed = requireText(tag, "tag", 60);
            unique.putIfAbsent(trimmed.toLowerCase(Locale.ROOT), trimmed);
        }
        return new LinkedHashSet<>(unique.values());
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}

