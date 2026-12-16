package com.manohar.aitripwarroom.trip;

import com.manohar.aitripwarroom.trip.dto.ChangeTripMemberRoleRequest;
import com.manohar.aitripwarroom.trip.dto.TripParticipantResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class TripMembershipService {

    private final TripRepository tripRepository;
    private final TripMembershipRepository membershipRepository;

    public TripMembershipService(
            TripRepository tripRepository,
            TripMembershipRepository membershipRepository
    ) {
        this.tripRepository = tripRepository;
        this.membershipRepository = membershipRepository;
    }

    @Transactional
    public TripParticipantResponse changeRole(
            UUID authenticatedUserId,
            UUID tripId,
            UUID memberUserId,
            ChangeTripMemberRoleRequest request
    ) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip was not found"));

        TripMembership callerMembership = membershipRepository.findByTrip_IdAndUser_Id(tripId, authenticatedUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You are not a member of this trip"
                ));

        if (callerMembership.getRole() != TripRole.LEADER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the Trip Leader can change member roles");
        }

        if (request.role() == TripRole.LEADER) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Leader role cannot be assigned through this endpoint"
            );
        }

        TripMembership targetMembership = membershipRepository.findByTrip_IdAndUser_Id(tripId, memberUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "The target user is not a member of this trip"
                ));

        if (trip.getLeaderUser().getId().equals(memberUserId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The current Trip Leader cannot be demoted; transfer leadership first"
            );
        }

        targetMembership.changeRole(request.role());
        membershipRepository.save(targetMembership);

        return new TripParticipantResponse(
                targetMembership.getUser().getId(),
                targetMembership.getUser().getDisplayName(),
                targetMembership.getRole(),
                targetMembership.getJoinedAt()
        );
    }
}
