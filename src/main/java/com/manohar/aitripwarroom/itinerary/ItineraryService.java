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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
public class ItineraryService {

    private final ItineraryItemRepository itemRepository;
    private final TripRepository tripRepository;
    private final TripMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public ItineraryService(
            ItineraryItemRepository itemRepository,
            TripRepository tripRepository,
            TripMembershipRepository membershipRepository,
            UserRepository userRepository,
            Clock clock
    ) {
        this.itemRepository = itemRepository;
        this.tripRepository = tripRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ItineraryItemResponse> getBoard(UUID userId, UUID tripId) {
        requireMembership(tripId, userId);
        return itemRepository.findAllByTrip_IdOrderByDayIndexAscStartTimeAsc(tripId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Creating an item is the board's pin action: the card is pinned into a
     * day/time slot and starts in the freely editable DRAFTING stage.
     */
    @Transactional
    public ItineraryItemResponse pinItem(UUID userId, UUID tripId, PinItineraryItemRequest request) {
        TripMembership membership = requireMembership(tripId, userId);
        requirePlannerOrLeader(membership);
        Trip trip = requireTrip(tripId);
        validatePosition(trip, request.dayIndex(), request.startTime(), request.endTime());

        User pinnedBy = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User account was not found"));

        ItineraryItem item = new ItineraryItem(
                trip,
                request.title().trim(),
                request.description() == null ? null : request.description().trim(),
                request.category(),
                request.dayIndex(),
                request.startTime(),
                request.endTime(),
                pinnedBy
        );

        return toResponse(itemRepository.save(item));
    }

    @Transactional
    public ItineraryItemResponse moveItem(
            UUID userId,
            UUID tripId,
            UUID itemId,
            MoveItineraryItemRequest request
    ) {
        TripMembership membership = requireMembership(tripId, userId);
        requirePlannerOrLeader(membership);
        Trip trip = requireTrip(tripId);
        validatePosition(trip, request.dayIndex(), request.startTime(), request.endTime());

        ItineraryItem current = requireItem(tripId, itemId);
        if (current.getLifecycleStage() != ItineraryLifecycleStage.DRAFTING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only DRAFTING itinerary items can be moved"
            );
        }

        if (current.getPositionVersion() != request.expectedPositionVersion()) {
            throw stalePosition(current, request.expectedPositionVersion());
        }

        int updated = itemRepository.moveIfVersionMatches(
                itemId,
                tripId,
                request.dayIndex(),
                request.startTime(),
                request.endTime(),
                request.expectedPositionVersion(),
                ItineraryLifecycleStage.DRAFTING,
                clock.instant()
        );

        if (updated == 0) {
            // A different request won the race. The repository clears its
            // persistence context after the atomic update, so this reload
            // reads the authoritative database state for the conflict body.
            ItineraryItem latest = requireItem(tripId, itemId);
            throw stalePosition(latest, request.expectedPositionVersion());
        }

        return toResponse(requireItem(tripId, itemId));
    }

    @Transactional
    public ItineraryItemResponse lockItem(UUID userId, UUID tripId, UUID itemId) {
        TripMembership membership = requireMembership(tripId, userId);
        requireLeader(membership);
        ItineraryItem item = requireItem(tripId, itemId);

        if (item.getLifecycleStage() != ItineraryLifecycleStage.LOCKED) {
            item.lock();
            item = itemRepository.save(item);
        }

        return toResponse(item);
    }

    @Transactional
    public ItineraryItemResponse unlockItem(UUID userId, UUID tripId, UUID itemId) {
        TripMembership membership = requireMembership(tripId, userId);
        requireLeader(membership);
        ItineraryItem item = requireItem(tripId, itemId);

        if (item.getLifecycleStage() != ItineraryLifecycleStage.LOCKED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only a LOCKED itinerary item can be overridden"
            );
        }

        item.unlock();
        return toResponse(itemRepository.save(item));
    }

    @Transactional
    public void removeItem(UUID userId, UUID tripId, UUID itemId) {
        TripMembership membership = requireMembership(tripId, userId);
        requirePlannerOrLeader(membership);
        ItineraryItem item = requireItem(tripId, itemId);

        if (item.getLifecycleStage() != ItineraryLifecycleStage.DRAFTING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only DRAFTING itinerary items can be removed; a Leader must unlock this item first"
            );
        }

        itemRepository.delete(item);
    }

    private Trip requireTrip(UUID tripId) {
        return tripRepository.findById(tripId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trip was not found"));
    }

    private TripMembership requireMembership(UUID tripId, UUID userId) {
        return membershipRepository.findByTrip_IdAndUser_Id(tripId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You are not a member of this trip"
                ));
    }

    private ItineraryItem requireItem(UUID tripId, UUID itemId) {
        return itemRepository.findByIdAndTrip_Id(itemId, tripId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Itinerary item was not found in this trip"
                ));
    }

    private void requirePlannerOrLeader(TripMembership membership) {
        if (membership.getRole() != TripRole.PLANNER && membership.getRole() != TripRole.LEADER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "The Viewer role cannot modify the itinerary board"
            );
        }
    }

    private void requireLeader(TripMembership membership) {
        if (membership.getRole() != TripRole.LEADER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only the Trip Leader can lock or override itinerary items"
            );
        }
    }

    private void validatePosition(Trip trip, int dayIndex, LocalTime startTime, LocalTime endTime) {
        if (endTime == null || startTime == null || !endTime.isAfter(startTime)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "endTime must be later than startTime"
            );
        }

        long tripDayCount = ChronoUnit.DAYS.between(trip.getStartDate(), trip.getEndDate()) + 1;
        if (dayIndex < 0 || dayIndex >= tripDayCount) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "dayIndex must be between 0 and " + (tripDayCount - 1)
            );
        }
    }

    private ItineraryPositionConflictException stalePosition(ItineraryItem current, long suppliedVersion) {
        return new ItineraryPositionConflictException(
                "The item changed since you last read it. Expected positionVersion "
                        + suppliedVersion + " but the current version is "
                        + current.getPositionVersion() + ". Reconcile using currentItem and retry.",
                toResponse(current)
        );
    }

    private ItineraryItemResponse toResponse(ItineraryItem item) {
        return new ItineraryItemResponse(
                item.getId(),
                item.getTrip().getId(),
                item.getVenueId(),
                item.getTitle(),
                item.getDescription(),
                item.getCategory(),
                item.getDayIndex(),
                item.getStartTime(),
                item.getEndTime(),
                item.getLifecycleStage(),
                item.getPinnedByUser().getId(),
                item.getPinnedAt(),
                item.getPositionVersion(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }
}
