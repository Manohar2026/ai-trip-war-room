package com.manohar.aitripwarroom.trip;

import com.manohar.aitripwarroom.trip.dto.ChangeTripMemberRoleRequest;
import com.manohar.aitripwarroom.trip.dto.TripParticipantResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trips/{tripId}/members")
public class TripMembershipController {

    private final TripMembershipService membershipService;

    public TripMembershipController(TripMembershipService membershipService) {
        this.membershipService = membershipService;
    }

    @PutMapping("/{memberUserId}/role")
    public Mono<TripParticipantResponse> changeRole(
            @PathVariable UUID tripId,
            @PathVariable UUID memberUserId,
            @Valid @RequestBody ChangeTripMemberRoleRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        UUID authenticatedUserId = UUID.fromString(jwt.getClaimAsString("userId"));
        return Mono.fromCallable(() -> membershipService.changeRole(
                        authenticatedUserId, tripId, memberUserId, request
                ))
                .subscribeOn(Schedulers.boundedElastic());
    }
}
