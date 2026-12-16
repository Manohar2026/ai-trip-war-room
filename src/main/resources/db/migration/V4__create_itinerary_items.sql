CREATE TABLE itinerary_items (
    id UUID PRIMARY KEY,
    trip_id UUID NOT NULL,
    venue_id UUID,
    title VARCHAR(160) NOT NULL,
    description VARCHAR(1000),
    category VARCHAR(20) NOT NULL,
    day_index INTEGER NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    lifecycle_stage VARCHAR(20) NOT NULL DEFAULT 'DRAFTING',
    pinned_by_user_id UUID NOT NULL,
    pinned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    position_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_itinerary_items_trip FOREIGN KEY (trip_id)
        REFERENCES trips (id) ON DELETE CASCADE,
    CONSTRAINT fk_itinerary_items_pinned_by FOREIGN KEY (pinned_by_user_id)
        REFERENCES users (id),
    CONSTRAINT ck_itinerary_items_category
        CHECK (category IN ('ACTIVITY', 'LODGING', 'DINING', 'TRANSPORT', 'OTHER')),
    CONSTRAINT ck_itinerary_items_lifecycle
        CHECK (lifecycle_stage IN ('DRAFTING', 'VOTING', 'LOCKED')),
    CONSTRAINT ck_itinerary_items_day_index CHECK (day_index >= 0),
    CONSTRAINT ck_itinerary_items_time_range CHECK (end_time > start_time),
    CONSTRAINT ck_itinerary_items_position_version CHECK (position_version >= 0)
);

CREATE INDEX idx_itinerary_items_trip_day_time
    ON itinerary_items (trip_id, day_index, start_time);

CREATE INDEX idx_itinerary_items_trip_lifecycle
    ON itinerary_items (trip_id, lifecycle_stage);
