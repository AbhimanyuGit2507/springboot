package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.CustomerProfileCreateRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfilePageResponse;
import edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileReplaceRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.exception.CustomerProfileNotFoundException;
import edu.sst.homerepairservicehub.exception.DuplicateCustomerProfileEmailException;
import edu.sst.homerepairservicehub.exception.InvalidRequestException;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import org.springframework.dao.DataIntegrityViolationException;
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
import java.util.regex.Pattern;

@Service
public class CustomerProfileService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MAX_TAGS = 10;

    private final CustomerProfileRepository customerProfileRepository;

    public CustomerProfileService(CustomerProfileRepository customerProfileRepository) {
        this.customerProfileRepository = customerProfileRepository;
    }

    @Transactional
    public CustomerProfileResponse create(CustomerProfileCreateRequest request) {
        if (request == null) {
            throw new InvalidRequestException("Request body is required");
        }

        String name = requireTrimmedLength(request.getName(), "name", 2, 100);
        String email = requireValidEmail(request.getEmail());
        String description = requireTrimmedLength(request.getDescription(), "description", 5, 1000);
        if (request.getTags() == null) {
            throw new InvalidRequestException("tags array is required");
        }
        Set<String> tags = normalizeTags(request.getTags());

        ensureEmailAvailable(email, null);

        CustomerProfile profile = new CustomerProfile();
        profile.setName(name);
        profile.setEmail(email);
        profile.setDescription(description);
        profile.setTags(tags);

        return toResponse(saveHandlingEmailConflict(profile, email));
    }

    @Transactional(readOnly = true)
    public CustomerProfilePageResponse findAll(int page, int size) {
        Pageable pageable = buildPageable(page, size);
        return toPageResponse(customerProfileRepository.findAll(pageable));
    }

    @Transactional(readOnly = true)
    public CustomerProfileResponse findById(Long id) {
        requirePositiveId(id, "id");
        return toResponse(findProfileOrThrow(id));
    }

    @Transactional
    public CustomerProfileResponse replace(Long id, CustomerProfileReplaceRequest request) {
        requirePositiveId(id, "id");
        if (request == null) {
            throw new InvalidRequestException("Request body is required");
        }

        CustomerProfile existing = findProfileOrThrow(id);

        String name = requireTrimmedLength(request.getName(), "name", 2, 100);
        String email = requireValidEmail(request.getEmail());
        String description = requireTrimmedLength(request.getDescription(), "description", 5, 1000);
        if (request.getTags() == null) {
            throw new InvalidRequestException("tags array is required");
        }
        Set<String> tags = normalizeTags(request.getTags());

        ensureEmailAvailable(email, existing.getId());

        existing.setName(name);
        existing.setEmail(email);
        existing.setDescription(description);
        existing.setTags(tags);

        return toResponse(saveHandlingEmailConflict(existing, email));
    }

    @Transactional
    public CustomerProfileResponse patch(Long id, CustomerProfilePatchRequest request) {
        requirePositiveId(id, "id");
        if (request == null) {
            throw new InvalidRequestException("Request body is required");
        }

        // Validate every supplied field before mutating the entity so failed PATCH requests change nothing
        String newName = null;
        if (request.isNameProvided()) {
            if (request.getName() == null) {
                throw new InvalidRequestException("name must not be null");
            }
            newName = requireTrimmedLength(request.getName(), "name", 2, 100);
        }

        String newEmail = null;
        if (request.isEmailProvided()) {
            if (request.getEmail() == null) {
                throw new InvalidRequestException("email must not be null");
            }
            newEmail = requireValidEmail(request.getEmail());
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

        CustomerProfile existing = findProfileOrThrow(id);

        if (request.isEmailProvided()) {
            ensureEmailAvailable(newEmail, existing.getId());
            existing.setEmail(newEmail);
        }
        if (request.isNameProvided()) {
            existing.setName(newName);
        }
        if (request.isDescriptionProvided()) {
            existing.setDescription(newDescription);
        }
        if (request.isTagsProvided()) {
            existing.setTags(newTags);
        }

        return toResponse(saveHandlingEmailConflict(existing, existing.getEmail()));
    }

    @Transactional(readOnly = true)
    public CustomerProfilePageResponse searchByTag(String tag, int page, int size) {
        String normalizedTag = requireTrimmedLength(tag, "tag", 1, 40);
        Pageable pageable = buildPageable(page, size);
        return toPageResponse(customerProfileRepository.findDistinctByTag(normalizedTag, pageable));
    }

    private CustomerProfile findProfileOrThrow(Long id) {
        return customerProfileRepository.findById(id)
                .orElseThrow(() -> new CustomerProfileNotFoundException(
                        "Customer profile not found with id: " + id));
    }

    private void ensureEmailAvailable(String email, Long currentProfileId) {
        customerProfileRepository.findByEmailIgnoreCase(email).ifPresent(other -> {
            if (currentProfileId == null || !other.getId().equals(currentProfileId)) {
                throw new DuplicateCustomerProfileEmailException(
                        "A customer profile already exists with email: " + email);
            }
        });
    }

    private CustomerProfile saveHandlingEmailConflict(CustomerProfile profile, String email) {
        try {
            return customerProfileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException ex) {
            throw new DuplicateCustomerProfileEmailException(
                    "A customer profile already exists with email: " + email);
        }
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

    private CustomerProfilePageResponse toPageResponse(Page<CustomerProfile> resultPage) {
        List<CustomerProfileResponse> content = resultPage.getContent()
                .stream()
                .map(this::toResponse)
                .toList();
        boolean noMatches = resultPage.getTotalElements() == 0;
        return new CustomerProfilePageResponse(
                content,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                noMatches || resultPage.isFirst(),
                noMatches || resultPage.isLast()
        );
    }

    private CustomerProfileResponse toResponse(CustomerProfile profile) {
        List<String> sortedTags = new ArrayList<>(profile.getTags());
        sortedTags.sort(String.CASE_INSENSITIVE_ORDER);
        return new CustomerProfileResponse(
                profile.getId(),
                profile.getName(),
                profile.getEmail(),
                profile.getDescription(),
                sortedTags,
                profile.getCreatedAt(),
                profile.getUpdatedAt()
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

    private String requireValidEmail(String rawEmail) {
        String trimmed = requireTrimmedLength(rawEmail, "email", 3, 254);
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw new InvalidRequestException("email must be a valid email address");
        }
        return trimmed.toLowerCase(Locale.ROOT);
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
