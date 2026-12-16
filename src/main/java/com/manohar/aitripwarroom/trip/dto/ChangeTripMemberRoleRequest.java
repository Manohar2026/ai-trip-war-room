package com.manohar.aitripwarroom.trip.dto;

import com.manohar.aitripwarroom.trip.TripRole;
import jakarta.validation.constraints.NotNull;

public record ChangeTripMemberRoleRequest(
        @NotNull
        TripRole role
) {
}
