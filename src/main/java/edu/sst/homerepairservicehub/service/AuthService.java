package edu.sst.homerepairservicehub.service;

import edu.sst.homerepairservicehub.dto.workflow.AuthLoginRequest;
import edu.sst.homerepairservicehub.dto.workflow.AuthRegisterRequest;
import edu.sst.homerepairservicehub.dto.workflow.AuthResponse;
import edu.sst.homerepairservicehub.entity.CustomerProfile;
import edu.sst.homerepairservicehub.entity.UserAccount;
import edu.sst.homerepairservicehub.entity.UserRole;
import edu.sst.homerepairservicehub.exception.ApiException;
import edu.sst.homerepairservicehub.repository.CustomerProfileRepository;
import edu.sst.homerepairservicehub.repository.UserAccountRepository;
import edu.sst.homerepairservicehub.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserAccountRepository userAccountRepository;
    private final CustomerProfileRepository customerProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserAccountRepository userAccountRepository,
            CustomerProfileRepository customerProfileRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.customerProfileRepository = customerProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(AuthRegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userAccountRepository.existsByEmailIgnoreCase(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account already exists with email: " + email);
        }

        UserAccount account = new UserAccount();
        account.setName(request.name().trim());
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(request.password()));
        account.setRole(request.role());

        if (request.role() == UserRole.CUSTOMER) {
            CustomerProfile profile = customerProfileRepository.findByEmailIgnoreCase(email)
                    .orElseGet(() -> {
                        CustomerProfile created = new CustomerProfile();
                        created.setName(request.name().trim());
                        created.setEmail(email);
                        created.setDescription("Customer on Home Repair Service Hub");
                        return customerProfileRepository.save(created);
                    });
            account.setCustomerProfile(profile);
        }

        UserAccount saved = userAccountRepository.save(account);
        return toAuthResponse(saved);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(AuthLoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        UserAccount account = userAccountRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        }

        return toAuthResponse(account);
    }

    private AuthResponse toAuthResponse(UserAccount account) {
        String token = jwtService.generateToken(account);
        Long profileId = account.getCustomerProfile() != null ? account.getCustomerProfile().getId() : null;
        return new AuthResponse(
                token,
                "Bearer",
                jwtService.getExpirationMs(),
                account.getId(),
                account.getName(),
                account.getEmail(),
                account.getRole(),
                profileId
        );
    }
}

