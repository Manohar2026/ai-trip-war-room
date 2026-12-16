package com.manohar.aitripwarroom.itinerary.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record MoveItineraryItemRequest(
        @Min(0)
        int dayIndex,

        @NotNull
        LocalTime startTime,

        @NotNull
        LocalTime endTime,

        @Min(0)
        long expectedPositionVersion
) {
}
