package com.manohar.aitripwarroom.itinerary.dto;

import com.manohar.aitripwarroom.itinerary.ItineraryCategory;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalTime;

public record PinItineraryItemRequest(
        @NotBlank
        @Size(max = 160)
        String title,

        @Size(max = 1000)
        String description,

        @NotNull
        ItineraryCategory category,

        @Min(0)
        int dayIndex,

        @NotNull
        LocalTime startTime,

        @NotNull
        LocalTime endTime
) {
}
