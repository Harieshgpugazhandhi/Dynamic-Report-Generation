package com.waypoint.reportbuilder.auth;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {
}
