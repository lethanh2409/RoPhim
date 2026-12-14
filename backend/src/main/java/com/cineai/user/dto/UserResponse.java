package com.cineai.user.dto;

import java.time.Instant;

import com.cineai.user.Role;
import com.cineai.user.User;

public record UserResponse(Long id, String email, String displayName, Role role, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole(),
                user.getCreatedAt());
    }
}
