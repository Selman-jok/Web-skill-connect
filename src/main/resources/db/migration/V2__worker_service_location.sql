ALTER TABLE worker_profiles
    ADD COLUMN service_latitude numeric(4,2),
    ADD COLUMN service_longitude numeric(5,2),
    ADD CONSTRAINT worker_service_location_valid CHECK (
        (service_latitude IS NULL AND service_longitude IS NULL) OR
        (service_latitude IS NOT NULL AND service_longitude IS NOT NULL AND
         service_latitude BETWEEN -90 AND 90 AND service_longitude BETWEEN -180 AND 180)
    );

CREATE INDEX worker_service_latitude_idx ON worker_profiles(service_latitude)
    WHERE verification = 'approved' AND service_latitude IS NOT NULL;
