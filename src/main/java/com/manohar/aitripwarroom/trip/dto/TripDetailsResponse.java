package com.manohar.aitripwarroom.trip.dto;

import com.manohar.aitripwarroom.trip.TripRole;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record TripDetailsResponse(
        UUID tripId,
        String destination,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal totalBudget,
        String currencyCode,
        int maxParticipants,
        String status,
        UUID leaderUserId,
        Instant createdAt,
        TripRole currentUserRole,
        List<TripParticipantResponse> participants
) {
    public TripDetailsResponse {
        participants = List.copyOf(participants);
    }
}
