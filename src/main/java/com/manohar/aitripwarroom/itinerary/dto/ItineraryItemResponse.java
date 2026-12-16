package com.manohar.aitripwarroom.itinerary.dto;

import com.manohar.aitripwarroom.itinerary.ItineraryCategory;
import com.manohar.aitripwarroom.itinerary.ItineraryLifecycleStage;

import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

public record ItineraryItemResponse(
        UUID itemId,
        UUID tripId,
        UUID venueId,
        String title,
        String description,
        ItineraryCategory category,
        int dayIndex,
        LocalTime startTime,
        LocalTime endTime,
        ItineraryLifecycleStage lifecycleStage,
        UUID pinnedByUserId,
        Instant pinnedAt,
        long positionVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
