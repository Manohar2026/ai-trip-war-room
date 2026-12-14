package com.manohar.aitripwarroom.trip;

import com.manohar.aitripwarroom.trip.dto.CreateTripRequest;
import com.manohar.aitripwarroom.trip.dto.CreateTripResponse;
import com.manohar.aitripwarroom.trip.dto.JoinTripRequest;
import com.manohar.aitripwarroom.trip.dto.TripDetailsResponse;
import com.manohar.aitripwarroom.user.User;
import com.manohar.aitripwarroom.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TripServiceTest {

    private TripRepository tripRepository;
    private TripMembershipRepository membershipRepository;
    private UserRepository userRepository;
    private TripService tripService;

    @BeforeEach
    void setUp() {
        tripRepository = mock(TripRepository.class);
        membershipRepository = mock(TripMembershipRepository.class);
        userRepository = mock(UserRepository.class);
        tripService = new TripService(tripRepository, membershipRepository, userRepository);
    }

    @Test
    void createTripMakesCreatorLeaderAndGeneratesInviteCode() {
        UUID leaderId = UUID.randomUUID();
        User leader = user(leaderId);
        when(userRepository.findById(leaderId)).thenReturn(Optional.of(leader));
        when(tripRepository.existsByInviteCode(any(String.class))).thenReturn(false);
        when(tripRepository.save(any(Trip.class))).thenAnswer(invocation -> {
            Trip saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(saved, "createdAt", Instant.parse("2026-12-01T10:00:00Z"));
            return saved;
        });

        CreateTripResponse response = tripService.createTrip(
                leaderId,
                new CreateTripRequest(
                        " Lisbon, Portugal ",
                        LocalDate.of(2026, 12, 10),
                        LocalDate.of(2026, 12, 14),
                        new BigDecimal("1200.00"),
                        null,
                        8
                )
        );

        assertNotNull(response.tripId());
        assertEquals("drafting", response.status());
        assertEquals(leaderId, response.leaderUserId());
        assertEquals(8, response.maxParticipants());
        assertEquals(1, response.participantCount());
        assertTrue(response.inviteCode().matches("[A-Z2-9]{2}-[A-Z2-9]{4}"));

        var tripCaptor = org.mockito.ArgumentCaptor.forClass(Trip.class);
        verify(tripRepository).save(tripCaptor.capture());
        assertEquals("Lisbon, Portugal", tripCaptor.getValue().getDestination());
        assertEquals("USD", tripCaptor.getValue().getCurrencyCode());

        var membershipCaptor = org.mockito.ArgumentCaptor.forClass(TripMembership.class);
        verify(membershipRepository).save(membershipCaptor.capture());
        assertEquals(TripRole.LEADER, membershipCaptor.getValue().getRole());
    }

    @Test
    void createTripRejectsEndDateBeforeStartDate() {
        UUID leaderId = UUID.randomUUID();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tripService.createTrip(
                        leaderId,
                        new CreateTripRequest(
                                "Lisbon",
                                LocalDate.of(2026, 12, 14),
                                LocalDate.of(2026, 12, 10),
                                new BigDecimal("1200.00"),
                                "EUR",
                                8
                        )
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(userRepository, never()).findById(any(UUID.class));
        verify(tripRepository, never()).save(any(Trip.class));
    }

    @Test
    void joiningTripAddsViewerMembershipAndReturnsParticipants() {
        UUID tripId = UUID.randomUUID();
        UUID leaderId = UUID.randomUUID();
        UUID joiningUserId = UUID.randomUUID();
        User leader = user(leaderId);
        User joiningUser = user(joiningUserId);
        Trip trip = trip(leader, tripId, 8);

        when(userRepository.findById(joiningUserId)).thenReturn(Optional.of(joiningUser));
        when(tripRepository.findByInviteCode("AB-7Q2K")).thenReturn(Optional.of(trip));
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, joiningUserId)).thenReturn(Optional.empty());
        when(membershipRepository.countByTrip_Id(tripId)).thenReturn(1L);

        AtomicReference<TripMembership> savedMembership = new AtomicReference<>();
        when(membershipRepository.save(any(TripMembership.class))).thenAnswer(invocation -> {
            TripMembership membership = invocation.getArgument(0);
            ReflectionTestUtils.setField(membership, "id", UUID.randomUUID());
            ReflectionTestUtils.setField(membership, "joinedAt", Instant.parse("2026-12-02T10:00:00Z"));
            savedMembership.set(membership);
            return membership;
        });
        when(membershipRepository.findAllByTrip_Id(tripId))
                .thenAnswer(invocation -> List.of(savedMembership.get()));

        TripDetailsResponse response = tripService.joinTrip(
                joiningUserId,
                new JoinTripRequest("ab-7q2k")
        );

        assertEquals(tripId, response.tripId());
        assertEquals(TripRole.VIEWER, response.currentUserRole());
        assertEquals(1, response.participants().size());
        assertEquals(joiningUserId, response.participants().getFirst().userId());
        assertEquals(TripRole.VIEWER, response.participants().getFirst().role());
    }

    @Test
    void joiningTripAtCapacityReturnsConflict() {
        UUID tripId = UUID.randomUUID();
        UUID leaderId = UUID.randomUUID();
        UUID joiningUserId = UUID.randomUUID();
        User leader = user(leaderId);
        User joiningUser = user(joiningUserId);

        when(userRepository.findById(joiningUserId)).thenReturn(Optional.of(joiningUser));
        when(tripRepository.findByInviteCode("AB-7Q2K")).thenReturn(Optional.of(trip(leader, tripId, 2)));
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, joiningUserId)).thenReturn(Optional.empty());
        when(membershipRepository.countByTrip_Id(tripId)).thenReturn(2L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tripService.joinTrip(joiningUserId, new JoinTripRequest("AB-7Q2K"))
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(membershipRepository, never()).save(any(TripMembership.class));
    }

    @Test
    void nonMemberCannotReadTripDetails() {
        UUID tripId = UUID.randomUUID();
        UUID callerId = UUID.randomUUID();
        Trip trip = trip(user(UUID.randomUUID()), tripId, 8);
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, callerId)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> tripService.getTrip(callerId, tripId)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(membershipRepository, never()).findAllByTrip_Id(tripId);
    }

    private User user(UUID userId) {
        User user = new User("Test User", "test-" + userId + "@example.com", "encoded-password");
        ReflectionTestUtils.setField(user, "id", userId);
        return user;
    }

    private Trip trip(User leader, UUID tripId, int maxParticipants) {
        Trip trip = new Trip(
                leader,
                "Lisbon, Portugal",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 14),
                new BigDecimal("1200.00"),
                "EUR",
                "AB-7Q2K",
                maxParticipants
        );
        ReflectionTestUtils.setField(trip, "id", tripId);
        ReflectionTestUtils.setField(trip, "createdAt", Instant.parse("2026-12-01T10:00:00Z"));
        return trip;
    }
}
