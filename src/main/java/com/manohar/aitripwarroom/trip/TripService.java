package com.manohar.aitripwarroom.trip;

import com.manohar.aitripwarroom.trip.dto.CreateTripRequest;
import com.manohar.aitripwarroom.trip.dto.CreateTripResponse;
import com.manohar.aitripwarroom.trip.dto.JoinTripRequest;
import com.manohar.aitripwarroom.trip.dto.TripDetailsResponse;
import com.manohar.aitripwarroom.trip.dto.TripParticipantResponse;
import com.manohar.aitripwarroom.user.User;
import com.manohar.aitripwarroom.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class TripService {

    private static final String INVITE_CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int INVITE_CODE_ATTEMPTS = 10;

    private final TripRepository tripRepository;
    private final TripMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    public TripService(
            TripRepository tripRepository,
            TripMembershipRepository membershipRepository,
            UserRepository userRepository
    ) {
        this.tripRepository = tripRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public CreateTripResponse createTrip(UUID authenticatedUserId, CreateTripRequest request) {
        if (request.endDate().isBefore(request.startDate())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "endDate must be on or after startDate"
            );
        }

        User leader = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user account was not found"
                ));

        String inviteCode = generateUniqueInviteCode();
        String currencyCode = request.currencyCode() == null || request.currencyCode().isBlank()
                ? "USD"
                : request.currencyCode().trim().toUpperCase(Locale.ROOT);

        Trip trip = new Trip(
                leader,
                request.destination().trim(),
                request.startDate(),
                request.endDate(),
                request.totalBudget(),
                currencyCode,
                inviteCode,
                request.maxParticipants()
        );

        Trip savedTrip = tripRepository.save(trip);
        membershipRepository.save(new TripMembership(savedTrip, leader, TripRole.LEADER));

        return new CreateTripResponse(
                savedTrip.getId(),
                savedTrip.getInviteCode(),
                statusValue(savedTrip),
                leader.getId(),
                savedTrip.getCreatedAt(),
                savedTrip.getMaxParticipants(),
                1
        );
    }

    @Transactional
    public TripDetailsResponse joinTrip(UUID authenticatedUserId, JoinTripRequest request) {
        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user account was not found"
                ));

        String inviteCode = request.inviteCode().trim().toUpperCase(Locale.ROOT);
        Trip trip = tripRepository.findByInviteCode(inviteCode)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No trip was found for this invite code"
                ));

        var existingMembership = membershipRepository.findByTrip_IdAndUser_Id(trip.getId(), user.getId());
        if (existingMembership.isPresent()) {
            return toDetailsResponse(trip, existingMembership.get().getRole());
        }

        if (trip.getStatus() == TripStatus.FINALIZED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A finalized trip cannot accept new participants"
            );
        }

        long currentParticipants = membershipRepository.countByTrip_Id(trip.getId());
        if (currentParticipants >= trip.getMaxParticipants()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This trip has reached its participant limit");
        }

        TripMembership membership = new TripMembership(trip, user, TripRole.VIEWER);
        membershipRepository.save(membership);

        return toDetailsResponse(trip, membership.getRole());
    }

    @Transactional(readOnly = true)
    public TripDetailsResponse getTrip(UUID authenticatedUserId, UUID tripId) {
        Trip trip = tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip was not found"));

        TripMembership membership = membershipRepository.findByTrip_IdAndUser_Id(tripId, authenticatedUserId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You are not a member of this trip"
                ));

        return toDetailsResponse(trip, membership.getRole());
    }

    private TripDetailsResponse toDetailsResponse(Trip trip, TripRole currentUserRole) {
        List<TripParticipantResponse> participants = membershipRepository.findAllByTrip_Id(trip.getId()).stream()
                .sorted(Comparator.comparing(TripMembership::getJoinedAt))
                .map(membership -> new TripParticipantResponse(
                        membership.getUser().getId(),
                        membership.getUser().getDisplayName(),
                        membership.getRole(),
                        membership.getJoinedAt()
                ))
                .toList();

        return new TripDetailsResponse(
                trip.getId(),
                trip.getDestination(),
                trip.getStartDate(),
                trip.getEndDate(),
                trip.getTotalBudget(),
                trip.getCurrencyCode(),
                trip.getMaxParticipants(),
                statusValue(trip),
                trip.getLeaderUser().getId(),
                trip.getCreatedAt(),
                currentUserRole,
                participants
        );
    }

    private String generateUniqueInviteCode() {
        for (int attempt = 0; attempt < INVITE_CODE_ATTEMPTS; attempt++) {
            StringBuilder rawCode = new StringBuilder(6);
            for (int i = 0; i < 6; i++) {
                rawCode.append(INVITE_CODE_ALPHABET.charAt(
                        secureRandom.nextInt(INVITE_CODE_ALPHABET.length())
                ));
            }

            String inviteCode = rawCode.substring(0, 2) + "-" + rawCode.substring(2);
            if (!tripRepository.existsByInviteCode(inviteCode)) {
                return inviteCode;
            }
        }

        throw new IllegalStateException("Could not generate a unique trip invite code");
    }

    private String statusValue(Trip trip) {
        return trip.getStatus().name().toLowerCase(Locale.ROOT);
    }
}
