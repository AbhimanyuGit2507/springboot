package edu.sst.homerepairservicehub.security;

import edu.sst.homerepairservicehub.entity.UserRole;

public record AuthenticatedUser(Long id, String email, String name, UserRole role) {
}

