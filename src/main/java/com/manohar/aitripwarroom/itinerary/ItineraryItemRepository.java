package com.manohar.aitripwarroom.itinerary;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ItineraryItemRepository extends JpaRepository<ItineraryItem, UUID> {

    List<ItineraryItem> findAllByTrip_IdOrderByDayIndexAscStartTimeAsc(UUID tripId);

    Optional<ItineraryItem> findByIdAndTrip_Id(UUID itemId, UUID tripId);

    /**
     * Atomic compare-and-set update. Only one writer can move a given version.
     * This uses optimistic concurrency rather than SELECT FOR UPDATE / row locks.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ItineraryItem item
               set item.dayIndex = :dayIndex,
                   item.startTime = :startTime,
                   item.endTime = :endTime,
                   item.positionVersion = item.positionVersion + 1,
                   item.updatedAt = :updatedAt
             where item.id = :itemId
               and item.trip.id = :tripId
               and item.positionVersion = :expectedPositionVersion
               and item.lifecycleStage = :draftingStage
            """)
    int moveIfVersionMatches(
            @Param("itemId") UUID itemId,
            @Param("tripId") UUID tripId,
            @Param("dayIndex") int dayIndex,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("expectedPositionVersion") long expectedPositionVersion,
            @Param("draftingStage") ItineraryLifecycleStage draftingStage,
            @Param("updatedAt") Instant updatedAt
    );

    void deleteByIdAndTrip_Id(UUID itemId, UUID tripId);
}
