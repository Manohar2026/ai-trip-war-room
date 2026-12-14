package com.manohar.aitripwarroom.trip.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record JoinTripRequest(
        @NotBlank
        @Pattern(
                regexp = "[A-Za-z0-9]{2}-[A-Za-z0-9]{4}",
                message = "inviteCode must match the format XX-XXXX"
        )
        String inviteCode
) {
}
