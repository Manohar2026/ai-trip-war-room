package com.manohar.aitripwarroom.itinerary;

import com.manohar.aitripwarroom.trip.Trip;
import com.manohar.aitripwarroom.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "itinerary_items")
public class ItineraryItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trip_id", nullable = false)
    private Trip trip;

    /*
     * The venue catalogue is introduced in a later milestone. Keeping this
     * nullable UUID now lets an item be linked to a VenueMetadata row later
     * without making the board depend on the unfinished catalogue module.
     */
    @Column(name = "venue_id")
    private UUID venueId;

    @Column(nullable = false, length = 160)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ItineraryCategory category;

    @Column(name = "day_index", nullable = false)
    private int dayIndex;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_stage", nullable = false, length = 20)
    private ItineraryLifecycleStage lifecycleStage = ItineraryLifecycleStage.DRAFTING;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pinned_by_user_id", nullable = false)
    private User pinnedByUser;

    @Column(name = "pinned_at", nullable = false, updatable = false)
    private Instant pinnedAt;

    @Column(name = "position_version", nullable = false)
    private long positionVersion = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ItineraryItem() {
        // Required by JPA.
    }

    public ItineraryItem(
            Trip trip,
            String title,
            String description,
            ItineraryCategory category,
            int dayIndex,
            LocalTime startTime,
            LocalTime endTime,
            User pinnedByUser
    ) {
        this.trip = trip;
        this.title = title;
        this.description = description;
        this.category = category;
        this.dayIndex = dayIndex;
        this.startTime = startTime;
        this.endTime = endTime;
        this.pinnedByUser = pinnedByUser;
        this.lifecycleStage = ItineraryLifecycleStage.DRAFTING;
        this.positionVersion = 0L;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        if (this.pinnedAt == null) {
            this.pinnedAt = now;
        }
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public void lock() {
        if (this.lifecycleStage == ItineraryLifecycleStage.LOCKED) {
            return;
        }
        this.lifecycleStage = ItineraryLifecycleStage.LOCKED;
    }

    public void unlock() {
        if (this.lifecycleStage != ItineraryLifecycleStage.LOCKED) {
            throw new IllegalStateException("Only a locked itinerary item can be unlocked");
        }
        this.lifecycleStage = ItineraryLifecycleStage.DRAFTING;
    }

    public UUID getId() {
        return id;
    }

    public Trip getTrip() {
        return trip;
    }

    public UUID getVenueId() {
        return venueId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public ItineraryCategory getCategory() {
        return category;
    }

    public int getDayIndex() {
        return dayIndex;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public ItineraryLifecycleStage getLifecycleStage() {
        return lifecycleStage;
    }

    public User getPinnedByUser() {
        return pinnedByUser;
    }

    public Instant getPinnedAt() {
        return pinnedAt;
    }

    public long getPositionVersion() {
        return positionVersion;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
