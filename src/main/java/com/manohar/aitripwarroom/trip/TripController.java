package com.manohar.aitripwarroom.trip;

import com.manohar.aitripwarroom.trip.dto.CreateTripRequest;
import com.manohar.aitripwarroom.trip.dto.CreateTripResponse;
import com.manohar.aitripwarroom.trip.dto.JoinTripRequest;
import com.manohar.aitripwarroom.trip.dto.TripDetailsResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips")
public class TripController {

    private final TripService tripService;

    public TripController(TripService tripService) {
        this.tripService = tripService;
    }

    @PostMapping
    public Mono<ResponseEntity<CreateTripResponse>> createTrip(
            @Valid @RequestBody CreateTripRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = authenticatedUserId(jwt);
        return Mono.fromCallable(() -> tripService.createTrip(userId, request))
                .subscribeOn(Schedulers.boundedElastic())
                .map(response -> ResponseEntity.status(HttpStatus.CREATED).body(response));
    }

    @PostMapping("/join")
    public Mono<TripDetailsResponse> joinTrip(
            @Valid @RequestBody JoinTripRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = authenticatedUserId(jwt);
        return Mono.fromCallable(() -> tripService.joinTrip(userId, request))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @GetMapping("/{tripId}")
    public Mono<TripDetailsResponse> getTrip(
            @PathVariable UUID tripId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID userId = authenticatedUserId(jwt);
        return Mono.fromCallable(() -> tripService.getTrip(userId, tripId))
                .subscribeOn(Schedulers.boundedElastic());
    }

    private UUID authenticatedUserId(Jwt jwt) {
        return UUID.fromString(jwt.getClaimAsString("userId"));
    }
}
