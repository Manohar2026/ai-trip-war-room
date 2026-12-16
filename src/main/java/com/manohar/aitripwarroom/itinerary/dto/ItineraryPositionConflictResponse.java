package com.manohar.aitripwarroom.itinerary.dto;

public record ItineraryPositionConflictResponse(
        String error,
        String message,
        ItineraryItemResponse currentItem,
        int status
) {
}
