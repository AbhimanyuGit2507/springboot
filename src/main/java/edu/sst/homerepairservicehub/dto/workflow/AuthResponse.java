package edu.sst.homerepairservicehub.dto.workflow;

import edu.sst.homerepairservicehub.entity.UserRole;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        Long userId,
        String name,
        String email,
        UserRole role,
        Long customerProfileId
) {
}

