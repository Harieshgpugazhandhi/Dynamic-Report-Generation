package com.waypoint.reportbuilder.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record TokenRequest(@Email @NotBlank String email) {
}
