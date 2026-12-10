package com.waypoint.reportbuilder.auth;

import com.waypoint.reportbuilder.domain.UserRole;

public record AppPrincipal(Long userId, Long accountId, UserRole role, String email) {
}
