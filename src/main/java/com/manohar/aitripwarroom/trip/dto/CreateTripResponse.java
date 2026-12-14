package com.manohar.aitripwarroom.trip.dto;

import java.time.Instant;
import java.util.UUID;

public record CreateTripResponse(
        UUID tripId,
        String inviteCode,
        String status,
        UUID leaderUserId,
        Instant createdAt,
        int maxParticipants,
        int participantCount
) {
}
