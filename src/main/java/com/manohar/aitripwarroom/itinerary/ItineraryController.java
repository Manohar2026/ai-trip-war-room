package com.manohar.aitripwarroom.itinerary;

import com.manohar.aitripwarroom.itinerary.dto.ItineraryItemResponse;
import com.manohar.aitripwarroom.itinerary.dto.ItineraryPositionConflictResponse;
import com.manohar.aitripwarroom.itinerary.dto.MoveItineraryItemRequest;
import com.manohar.aitripwarroom.itinerary.dto.PinItineraryItemRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/itinerary-items")
public class ItineraryController {

    private final ItineraryService itineraryService;

    public ItineraryController(ItineraryService itineraryService) {
        this.itineraryService = itineraryService;
    }

    @GetMapping
    public Mono<List<ItineraryItemResponse>> getBoard(
            @PathVariable UUID tripId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = authenticatedUserId(jwt);
        return Mono.fromCallable(() -> itineraryService.getBoard(userId, tripId))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @PostMapping
    public Mono<ResponseEntity<ItineraryItemResponse>> pinItem(
            @PathVariable UUID tripId,
            @Valid @RequestBody PinItineraryItemRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = authenticatedUserId(jwt);
        return Mono.fromCallable(() -> itineraryService.pinItem(userId, tripId, request))
                .subscribeOn(Schedulers.boundedElastic())
                .map(response -> ResponseEntity.status(HttpStatus.CREATED).body(response));
    }

    @PatchMapping("/{itemId}/position")
    public Mono<ResponseEntity<?>> moveItem(
            @PathVariable UUID tripId,
            @PathVariable UUID itemId,
            @Valid @RequestBody MoveItineraryItemRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = authenticatedUserId(jwt);
        return Mono.fromCallable(() -> itineraryService.moveItem(userId, tripId, itemId, request))
                .subscribeOn(Schedulers.boundedElastic())
                .<ResponseEntity<?>>map(response -> ResponseEntity.ok(response))
                .onErrorResume(
                        ItineraryPositionConflictException.class,
                        exception -> Mono.just(ResponseEntity.status(HttpStatus.CONFLICT)
                                .body(new ItineraryPositionConflictResponse(
                                        "ITINERARY_POSITION_CONFLICT",
                                        exception.getMessage(),
                                        exception.getCurrentItem()
                                )))
                );
    }

    @PostMapping("/{itemId}/lock")
    public Mono<ItineraryItemResponse> lockItem(
            @PathVariable UUID tripId,
            @PathVariable UUID itemId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = authenticatedUserId(jwt);
        return Mono.fromCallable(() -> itineraryService.lockItem(userId, tripId, itemId))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @PostMapping("/{itemId}/unlock")
    public Mono<ItineraryItemResponse> unlockItem(
            @PathVariable UUID tripId,
            @PathVariable UUID itemId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = authenticatedUserId(jwt);
        return Mono.fromCallable(() -> itineraryService.unlockItem(userId, tripId, itemId))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @DeleteMapping("/{itemId}")
    public Mono<ResponseEntity<Void>> removeItem(
            @PathVariable UUID tripId,
            @PathVariable UUID itemId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = authenticatedUserId(jwt);
        return Mono.fromRunnable(() -> itineraryService.removeItem(userId, tripId, itemId))
                .subscribeOn(Schedulers.boundedElastic())
                .thenReturn(ResponseEntity.noContent().build());
    }

    private UUID authenticatedUserId(Jwt jwt) {
        return UUID.fromString(jwt.getClaimAsString("userId"));
    }
}
