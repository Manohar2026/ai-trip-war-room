package com.manohar.aitripwarroom.itinerary;

import com.manohar.aitripwarroom.itinerary.dto.ItineraryItemResponse;

public class ItineraryPositionConflictException extends RuntimeException {

    private final ItineraryItemResponse currentItem;

    public ItineraryPositionConflictException(String message, ItineraryItemResponse currentItem) {
        super(message);
        this.currentItem = currentItem;
    }

    public ItineraryItemResponse getCurrentItem() {
        return currentItem;
    }
}
