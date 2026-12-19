package com.orbit.backend.dto;

import com.orbit.backend.entity.User;
public record RefreshTokenGrant(User user, String rawToken) {
}
