package com.manohar.aitripwarroom.itinerary;

import com.manohar.aitripwarroom.itinerary.dto.ItineraryItemResponse;
import com.manohar.aitripwarroom.itinerary.dto.MoveItineraryItemRequest;
import com.manohar.aitripwarroom.itinerary.dto.PinItineraryItemRequest;
import com.manohar.aitripwarroom.trip.Trip;
import com.manohar.aitripwarroom.trip.TripMembership;
import com.manohar.aitripwarroom.trip.TripMembershipRepository;
import com.manohar.aitripwarroom.trip.TripRepository;
import com.manohar.aitripwarroom.trip.TripRole;
import com.manohar.aitripwarroom.user.User;
import com.manohar.aitripwarroom.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ItineraryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T00:00:00Z");

    private ItineraryItemRepository itemRepository;
    private TripRepository tripRepository;
    private TripMembershipRepository membershipRepository;
    private UserRepository userRepository;
    private ItineraryService itineraryService;

    @BeforeEach
    void setUp() {
        itemRepository = mock(ItineraryItemRepository.class);
        tripRepository = mock(TripRepository.class);
        membershipRepository = mock(TripMembershipRepository.class);
        userRepository = mock(UserRepository.class);
        itineraryService = new ItineraryService(
                itemRepository,
                tripRepository,
                membershipRepository,
                userRepository,
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void viewerCannotPinAnItem() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Trip trip = trip(tripId, userId);
        User user = user(userId);
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, userId))
                .thenReturn(Optional.of(new TripMembership(trip, user, TripRole.VIEWER)));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> itineraryService.pinItem(userId, tripId, pinRequest())
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(tripRepository, never()).findById(tripId);
        verify(itemRepository, never()).save(any(ItineraryItem.class));
    }

    @Test
    void plannerCanPinAnItemAndItStartsInDrafting() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        Trip trip = trip(tripId, UUID.randomUUID());
        User user = user(userId);
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, userId))
                .thenReturn(Optional.of(new TripMembership(trip, user, TripRole.PLANNER)));
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(itemRepository.save(any(ItineraryItem.class))).thenAnswer(invocation -> {
            ItineraryItem saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", itemId);
            ReflectionTestUtils.setField(saved, "pinnedAt", NOW);
            ReflectionTestUtils.setField(saved, "createdAt", NOW);
            ReflectionTestUtils.setField(saved, "updatedAt", NOW);
            return saved;
        });

        ItineraryItemResponse response = itineraryService.pinItem(userId, tripId, pinRequest());

        assertEquals(itemId, response.itemId());
        assertEquals("Belém Tower", response.title());
        assertEquals(ItineraryLifecycleStage.DRAFTING, response.lifecycleStage());
        assertEquals(0L, response.positionVersion());
        assertEquals(userId, response.pinnedByUserId());
    }

    @Test
    void pinRejectsDayOutsideTripDateRange() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Trip trip = trip(tripId, UUID.randomUUID());
        User user = user(userId);
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, userId))
                .thenReturn(Optional.of(new TripMembership(trip, user, TripRole.PLANNER)));
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> itineraryService.pinItem(userId, tripId, new PinItineraryItemRequest(
                        "Late activity", "Outside trip", ItineraryCategory.ACTIVITY,
                        4, LocalTime.of(10, 0), LocalTime.of(11, 0)
                ))
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(itemRepository, never()).save(any(ItineraryItem.class));
    }

    @Test
    void moveUsesCompareAndSetAndReturnsNewPositionVersion() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        Trip trip = trip(tripId, UUID.randomUUID());
        User user = user(userId);
        ItineraryItem current = item(trip, user, itemId, 0L, ItineraryLifecycleStage.DRAFTING, 0);
        ItineraryItem moved = item(trip, user, itemId, 1L, ItineraryLifecycleStage.DRAFTING, 1);
        ReflectionTestUtils.setField(moved, "dayIndex", 1);
        ReflectionTestUtils.setField(moved, "startTime", LocalTime.of(12, 0));
        ReflectionTestUtils.setField(moved, "endTime", LocalTime.of(13, 0));

        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, userId))
                .thenReturn(Optional.of(new TripMembership(trip, user, TripRole.PLANNER)));
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(itemRepository.findByIdAndTrip_Id(itemId, tripId)).thenReturn(Optional.of(current), Optional.of(moved));
        when(itemRepository.moveIfVersionMatches(
                eq(itemId), eq(tripId), eq(1), eq(LocalTime.of(12, 0)), eq(LocalTime.of(13, 0)),
                eq(0L), eq(ItineraryLifecycleStage.DRAFTING), eq(NOW)
        )).thenReturn(1);

        ItineraryItemResponse response = itineraryService.moveItem(
                userId,
                tripId,
                itemId,
                new MoveItineraryItemRequest(1, LocalTime.of(12, 0), LocalTime.of(13, 0), 0L)
        );

        assertEquals(1, response.dayIndex());
        assertEquals(1L, response.positionVersion());
        verify(itemRepository).moveIfVersionMatches(
                itemId, tripId, 1, LocalTime.of(12, 0), LocalTime.of(13, 0),
                0L, ItineraryLifecycleStage.DRAFTING, NOW
        );
    }

    @Test
    void staleMoveReturnsAuthoritativeCurrentItem() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        Trip trip = trip(tripId, UUID.randomUUID());
        User user = user(userId);
        ItineraryItem current = item(trip, user, itemId, 2L, ItineraryLifecycleStage.DRAFTING, 2);

        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, userId))
                .thenReturn(Optional.of(new TripMembership(trip, user, TripRole.PLANNER)));
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(itemRepository.findByIdAndTrip_Id(itemId, tripId)).thenReturn(Optional.of(current));

        ItineraryPositionConflictException exception = assertThrows(
                ItineraryPositionConflictException.class,
                () -> itineraryService.moveItem(
                        userId,
                        tripId,
                        itemId,
                        new MoveItineraryItemRequest(
                                1, LocalTime.of(12, 0), LocalTime.of(13, 0), 1L
                        )
                )
        );

        assertEquals(2L, exception.getCurrentItem().positionVersion());
        assertEquals(itemId, exception.getCurrentItem().itemId());
        verify(itemRepository, never()).moveIfVersionMatches(
                any(), any(), any(Integer.class), any(), any(), any(Long.class), any(), any()
        );
    }

    @Test
    void leaderCanLockAndOverrideAnItem() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        Trip trip = trip(tripId, userId);
        User leader = user(userId);
        ItineraryItem item = item(trip, leader, itemId, 0L, ItineraryLifecycleStage.DRAFTING, 0);

        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, userId))
                .thenReturn(Optional.of(new TripMembership(trip, leader, TripRole.LEADER)));
        when(itemRepository.findByIdAndTrip_Id(itemId, tripId)).thenReturn(Optional.of(item));

        when(itemRepository.save(any(ItineraryItem.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ItineraryItemResponse locked = itineraryService.lockItem(userId, tripId, itemId);
        assertEquals(ItineraryLifecycleStage.LOCKED, locked.lifecycleStage());

        ItineraryItemResponse unlocked = itineraryService.unlockItem(userId, tripId, itemId);
        assertEquals(ItineraryLifecycleStage.DRAFTING, unlocked.lifecycleStage());
    }

    @Test
    void plannerCannotLockAnItem() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        Trip trip = trip(tripId, UUID.randomUUID());
        User planner = user(userId);
        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, userId))
                .thenReturn(Optional.of(new TripMembership(trip, planner, TripRole.PLANNER)));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> itineraryService.lockItem(userId, tripId, itemId)
        );

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(itemRepository, never()).findByIdAndTrip_Id(itemId, tripId);
    }

    @Test
    void cannotMoveLockedItem() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        Trip trip = trip(tripId, UUID.randomUUID());
        User planner = user(userId);
        ItineraryItem locked = item(trip, planner, itemId, 0L, ItineraryLifecycleStage.LOCKED, 0);

        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, userId))
                .thenReturn(Optional.of(new TripMembership(trip, planner, TripRole.PLANNER)));
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(itemRepository.findByIdAndTrip_Id(itemId, tripId)).thenReturn(Optional.of(locked));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> itineraryService.moveItem(
                        userId,
                        tripId,
                        itemId,
                        new MoveItineraryItemRequest(
                                1, LocalTime.of(12, 0), LocalTime.of(13, 0), 0L
                        )
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(itemRepository, never()).moveIfVersionMatches(
                any(), any(), any(Integer.class), any(), any(), any(Long.class), any(), any()
        );
    }

    @Test
    void compareAndSetRaceReturnsLatestDatabaseState() {
        UUID tripId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        Trip trip = trip(tripId, UUID.randomUUID());
        User planner = user(userId);
        ItineraryItem beforeRace = item(trip, planner, itemId, 0L, ItineraryLifecycleStage.DRAFTING, 0);
        ItineraryItem afterRace = item(trip, planner, itemId, 1L, ItineraryLifecycleStage.DRAFTING, 1);

        when(membershipRepository.findByTrip_IdAndUser_Id(tripId, userId))
                .thenReturn(Optional.of(new TripMembership(trip, planner, TripRole.PLANNER)));
        when(tripRepository.findById(tripId)).thenReturn(Optional.of(trip));
        when(itemRepository.findByIdAndTrip_Id(itemId, tripId))
                .thenReturn(Optional.of(beforeRace), Optional.of(afterRace));
        when(itemRepository.moveIfVersionMatches(
                eq(itemId), eq(tripId), eq(1), eq(LocalTime.of(12, 0)), eq(LocalTime.of(13, 0)),
                eq(0L), eq(ItineraryLifecycleStage.DRAFTING), eq(NOW)
        )).thenReturn(0);

        ItineraryPositionConflictException exception = assertThrows(
                ItineraryPositionConflictException.class,
                () -> itineraryService.moveItem(
                        userId,
                        tripId,
                        itemId,
                        new MoveItineraryItemRequest(
                                1, LocalTime.of(12, 0), LocalTime.of(13, 0), 0L
                        )
                )
        );

        assertEquals(1L, exception.getCurrentItem().positionVersion());
        verify(itemRepository).moveIfVersionMatches(
                itemId, tripId, 1, LocalTime.of(12, 0), LocalTime.of(13, 0),
                0L, ItineraryLifecycleStage.DRAFTING, NOW
        );
    }

    private PinItineraryItemRequest pinRequest() {
        return new PinItineraryItemRequest(
                "Belém Tower",
                "Visit the historic tower",
                ItineraryCategory.ACTIVITY,
                0,
                LocalTime.of(9, 0),
                LocalTime.of(11, 0)
        );
    }

    private User user(UUID userId) {
        User user = new User("Board User", "board-" + userId + "@example.com", "encoded-password");
        ReflectionTestUtils.setField(user, "id", userId);
        return user;
    }

    private Trip trip(UUID tripId, UUID leaderId) {
        Trip trip = new Trip(
                user(leaderId),
                "Lisbon, Portugal",
                LocalDate.of(2027, 4, 10),
                LocalDate.of(2027, 4, 13),
                new BigDecimal("1200.00"),
                "EUR",
                "AB-7Q2K",
                8
        );
        ReflectionTestUtils.setField(trip, "id", tripId);
        return trip;
    }

    private ItineraryItem item(
            Trip trip,
            User pinnedBy,
            UUID itemId,
            long positionVersion,
            ItineraryLifecycleStage stage,
            int dayIndex
    ) {
        ItineraryItem item = new ItineraryItem(
                trip,
                "Belém Tower",
                "Visit the historic tower",
                ItineraryCategory.ACTIVITY,
                dayIndex,
                LocalTime.of(9, 0),
                LocalTime.of(11, 0),
                pinnedBy
        );
        ReflectionTestUtils.setField(item, "id", itemId);
        ReflectionTestUtils.setField(item, "pinnedAt", NOW);
        ReflectionTestUtils.setField(item, "createdAt", NOW);
        ReflectionTestUtils.setField(item, "updatedAt", NOW);
        ReflectionTestUtils.setField(item, "positionVersion", positionVersion);
        ReflectionTestUtils.setField(item, "lifecycleStage", stage);
        return item;
    }
}
