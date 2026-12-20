package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.CustomerProfileCreateRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfilePatchRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileReplaceRequest;
import edu.sst.homerepairservicehub.dto.CustomerProfileResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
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
import java.util.regex.Pattern;

@Service
public class CustomerProfileService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final CustomerProfileRepository customerProfileRepository;

    public CustomerProfileService(CustomerProfileRepository customerProfileRepository) {
        this.customerProfileRepository = customerProfileRepository;
    }

    @Transactional
    public CustomerProfileResponse create(CustomerProfileCreateRequest request) {
        if (request == null) {
            throw badRequest("Request body is required");
        }

        String name = requireText(request.getName(), "name", 120);
        String email = requireValidEmail(request.getEmail());
        String description = requireText(request.getDescription(), "description", 1000);
        Set<String> tags = normalizeTags(request.getTags());

        ensureEmailAvailable(email, null);

        CustomerProfile profile = new CustomerProfile();
        profile.setName(name);
        profile.setEmail(email);
        profile.setDescription(description);
        profile.setTags(tags);

        return toResponse(customerProfileRepository.save(profile));
    }

    @Transactional(readOnly = true)
    public List<CustomerProfileResponse> findAll() {
        return customerProfileRepository.findAll()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerProfileResponse findById(Long id) {
        CustomerProfile profile = findProfileOrThrow(id);
        return toResponse(profile);
    }

    @Transactional
    public CustomerProfileResponse replace(Long id, CustomerProfileReplaceRequest request) {
        if (request == null) {
            throw badRequest("Request body is required");
        }

        CustomerProfile existing = findProfileOrThrow(id);

        String name = requireText(request.getName(), "name", 120);
        String email = requireValidEmail(request.getEmail());
        String description = requireText(request.getDescription(), "description", 1000);
        Set<String> tags = normalizeTags(request.getTags());

        ensureEmailAvailable(email, existing.getId());

        existing.setName(name);
        existing.setEmail(email);
        existing.setDescription(description);
        existing.setTags(tags);

        return toResponse(customerProfileRepository.save(existing));
    }

    @Transactional
    public CustomerProfileResponse patch(Long id, CustomerProfilePatchRequest request) {
        if (request == null) {
            throw badRequest("Request body is required");
        }

        CustomerProfile existing = findProfileOrThrow(id);

        if (request.getName() != null) {
            existing.setName(requireText(request.getName(), "name", 120));
        }

        if (request.getEmail() != null) {
            String email = requireValidEmail(request.getEmail());
            ensureEmailAvailable(email, existing.getId());
            existing.setEmail(email);
        }

        if (request.getDescription() != null) {
            existing.setDescription(requireText(request.getDescription(), "description", 1000));
        }

        if (request.getTags() != null) {
            existing.setTags(normalizeTags(request.getTags()));
        }

        return toResponse(customerProfileRepository.save(existing));
    }

    @Transactional(readOnly = true)
    public List<CustomerProfileResponse> searchByTag(String tag) {
        String normalizedTag = requireText(tag, "tag", 60);
        return customerProfileRepository.findDistinctByTag(normalizedTag)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private CustomerProfile findProfileOrThrow(Long id) {
        return customerProfileRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Customer profile not found with id: " + id));
    }

    private void ensureEmailAvailable(String email, Long currentProfileId) {
        customerProfileRepository.findByEmailIgnoreCase(email).ifPresent(other -> {
            if (currentProfileId == null || !other.getId().equals(currentProfileId)) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "A customer profile already exists with email: " + email);
            }
        });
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

    private String requireValidEmail(String rawEmail) {
        String trimmed = requireText(rawEmail, "email", 180);
        if (!EMAIL_PATTERN.matcher(trimmed).matches()) {
            throw badRequest("email must be a valid email address");
        }
        return trimmed.toLowerCase(Locale.ROOT);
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

