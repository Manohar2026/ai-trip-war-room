package com.manohar.aitripwarroom.itinerary;

import com.manohar.aitripwarroom.itinerary.dto.ItineraryApiErrorResponse;
import com.manohar.aitripwarroom.itinerary.dto.ItineraryPositionConflictResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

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
                        exception.getCurrentItem(),
                        HttpStatus.CONFLICT.value()
                )
        );
    }

    /**
     * Converts service-layer HTTP exceptions into one predictable JSON shape.
     * This keeps permission failures and lifecycle conflicts easy for clients
     * (including the React UI) to interpret without depending on framework defaults.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ItineraryApiErrorResponse> handleResponseStatus(
            ResponseStatusException exception
    ) {
        int status = exception.getStatusCode().value();
        HttpStatus httpStatus = HttpStatus.resolve(status);
        String error = httpStatus == null ? "HTTP_" + status : httpStatus.name();
        String message = exception.getReason() == null
                ? exception.getMessage()
                : exception.getReason();

        return ResponseEntity.status(exception.getStatusCode()).body(
                new ItineraryApiErrorResponse(status, error, message)
        );
    }
}
