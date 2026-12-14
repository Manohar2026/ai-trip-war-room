ALTER TABLE trips
    ADD COLUMN max_participants INTEGER NOT NULL DEFAULT 8;

ALTER TABLE trips
    ADD CONSTRAINT ck_trips_max_participants
        CHECK (max_participants BETWEEN 2 AND 100);
