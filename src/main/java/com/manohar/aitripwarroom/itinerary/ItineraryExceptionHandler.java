package com.manohar.aitripwarroom.itinerary;

import com.manohar.aitripwarroom.itinerary.dto.ItineraryPositionConflictResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ItineraryExceptionHandler {

    @ExceptionHandler(ItineraryPositionConflictException.class)
    public ResponseEntity<ItineraryPositionConflictResponse> handlePositionConflict(
            ItineraryPositionConflictException exception
    ) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                new ItineraryPositionConflictResponse(
                        "ITINERARY_POSITION_CONFLICT",
                        exception.getMessage(),
                        exception.getCurrentItem()
                )
        );
    }
}
