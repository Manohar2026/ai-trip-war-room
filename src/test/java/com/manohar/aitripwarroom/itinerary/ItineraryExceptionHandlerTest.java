package com.manohar.aitripwarroom.itinerary;

import com.manohar.aitripwarroom.itinerary.dto.ItineraryApiErrorResponse;
import com.manohar.aitripwarroom.itinerary.dto.ItineraryPositionConflictResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ItineraryExceptionHandlerTest {

    private final ItineraryExceptionHandler handler = new ItineraryExceptionHandler();

    @Test
    void viewerPermissionFailureHasConsistentForbiddenResponse() {
        ResponseStatusException exception = new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "The Viewer role cannot modify the itinerary board"
        );

        ResponseEntity<ItineraryApiErrorResponse> response =
                handler.handleResponseStatus(exception);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(403, response.getBody().status());
        assertEquals("FORBIDDEN", response.getBody().error());
        assertEquals("The Viewer role cannot modify the itinerary board", response.getBody().message());
    }

    @Test
    void lockedItemFailureHasConsistentConflictResponse() {
        ResponseStatusException exception = new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Only DRAFTING itinerary items can be moved"
        );

        ResponseEntity<ItineraryApiErrorResponse> response =
                handler.handleResponseStatus(exception);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(409, response.getBody().status());
        assertEquals("CONFLICT", response.getBody().error());
    }

    @Test
    void stalePositionFailureIncludesCurrentItemAndConflictStatus() {
        ItineraryPositionConflictException exception = new ItineraryPositionConflictException(
                "The item changed since you last read it.",
                null
        );

        ResponseEntity<ItineraryPositionConflictResponse> response =
                handler.handlePositionConflict(exception);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(409, response.getBody().status());
        assertEquals("ITINERARY_POSITION_CONFLICT", response.getBody().error());
        assertEquals(exception.getMessage(), response.getBody().message());
    }
}
