package com.manohar.aitripwarroom.trip;

import com.manohar.aitripwarroom.trip.dto.ChangeTripMemberRoleRequest;
import com.manohar.aitripwarroom.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TripMembershipServiceTest {

    private TripRepository tripRepository;
    private TripMembershipRepository membershipRepository;
    private TripMembershipService membershipService;

    @BeforeEach
    void setUp() {
        tripRepository = mock(TripRepository.class);
        membershipRepository = mock(TripMembershipRepository.class);
        membershipService = new TripMembershipService(tripRepository, membershipRepository);
    }

    @Test
    void leaderCanPromoteViewerToPlanner() {
        UUID tripId = UUID.randomUUID();
        UUID leaderId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        Trip trip = trip(tripId, leaderId);
        User leader = user(leaderId);
        User member = user(memberId);
        TripMembership leaderMembership = new TripMembership(trip, leader, TripRole.LEADER);
        TripMembership targetMembership = new TripMembership(trip, member, TripRole.VIEWER);

        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, leaderId))
                .thenReturn(Optional.of(leaderMembership));
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, memberId))
                .thenReturn(Optional.of(targetMembership));
        when(membershipRepository.save(any(TripMembership.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = membershipService.changeRole(
                leaderId,
                tripId,
                memberId,
                new ChangeTripMemberRoleRequest(TripRole.PLANNER)
        );

        assertEquals(memberId, response.userId());
        assertEquals(TripRole.PLANNER, response.role());
        verify(membershipRepository).save(targetMembership);
    }

    @Test
    void plannerCannotChangeOtherMemberRoles() {
        UUID tripId = UUID.randomUUID();
        UUID plannerId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        Trip trip = trip(tripId, UUID.randomUUID());

        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, plannerId))
                .thenReturn(Optional.of(new TripMembership(trip, user(plannerId), TripRole.PLANNER)));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.changeRole(
                        plannerId,
                        tripId,
                        memberId,
                        new ChangeTripMemberRoleRequest(TripRole.VIEWER)
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(membershipRepository, never()).findByTrip_IdAndUser_Id(tripId, memberId);
        verify(membershipRepository, never()).save(any(TripMembership.class));
    }

    @Test
    void leaderRoleCannotBeAssignedThroughMemberRoleEndpoint() {
        UUID tripId = UUID.randomUUID();
        UUID leaderId = UUID.randomUUID();
        UUID memberId = UUID.randomUUID();
        Trip trip = trip(tripId, leaderId);

        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, leaderId))
                .thenReturn(Optional.of(new TripMembership(trip, user(leaderId), TripRole.LEADER)));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.changeRole(
                        leaderId,
                        tripId,
                        memberId,
                        new ChangeTripMemberRoleRequest(TripRole.LEADER)
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(membershipRepository, never()).findByTrip_IdAndUser_Id(tripId, memberId);
    }

    @Test
    void currentLeaderCannotBeDemotedThroughMemberRoleEndpoint() {
        UUID tripId = UUID.randomUUID();
        UUID leaderId = UUID.randomUUID();
        Trip trip = trip(tripId, leaderId);
        TripMembership leaderMembership = new TripMembership(trip, user(leaderId), TripRole.LEADER);

        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, leaderId))
                .thenReturn(Optional.of(leaderMembership));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> membershipService.changeRole(
                        leaderId,
                        tripId,
                        leaderId,
                        new ChangeTripMemberRoleRequest(TripRole.VIEWER)
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(membershipRepository, never()).save(any(TripMembership.class));
    }

    private User user(UUID id) {
        User user = new User("Test Member", "member-" + id + "@example.com", "encoded-password");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private Trip trip(UUID id, UUID leaderId) {
        Trip trip = new Trip(
                user(leaderId),
                "Lisbon, Portugal",
                LocalDate.of(2027, 4, 10),
                LocalDate.of(2027, 4, 14),
                new BigDecimal("1200.00"),
                "EUR",
                "AB-7Q2K",
                8
        );
        ReflectionTestUtils.setField(trip, "id", id);
        return trip;
    }
}
