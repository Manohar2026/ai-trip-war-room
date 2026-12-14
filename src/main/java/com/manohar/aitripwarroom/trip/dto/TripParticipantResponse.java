package com.manohar.aitripwarroom.trip.dto;

import com.manohar.aitripwarroom.trip.TripRole;

import java.time.Instant;
import java.util.UUID;

public record TripParticipantResponse(
        UUID userId,
        String displayName,
        TripRole role,
        Instant joinedAt
) {
}
