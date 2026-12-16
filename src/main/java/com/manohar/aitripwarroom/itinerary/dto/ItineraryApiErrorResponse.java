package com.manohar.aitripwarroom.itinerary.dto;

public record ItineraryApiErrorResponse(
        int status,
        String error,
        String message
) {
}
