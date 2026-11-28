CREATE TABLE deliveries (
    id                      uuid         PRIMARY KEY,
    sender_id               uuid         NOT NULL REFERENCES users (id),
    receiver_id             uuid         NOT NULL REFERENCES users (id),
    driver_id               uuid         NOT NULL REFERENCES users (id),
    pickup_location_id      uuid         NOT NULL REFERENCES locations (id),
    destination_location_id uuid         NOT NULL REFERENCES locations (id),
    package_description     varchar(500) NOT NULL,
    package_size            varchar(20)  NOT NULL,
    delivery_fee            bigint       NOT NULL,
    status                  varchar(30)  NOT NULL,
    pickup_code             varchar(10)  NOT NULL,
    delivery_code           varchar(10)  NOT NULL,
    version                 bigint       NOT NULL DEFAULT 0,
    created_at              timestamptz  NOT NULL DEFAULT now(),
    completed_at            timestamptz,

    CONSTRAINT ck_deliveries_parties CHECK (sender_id <> receiver_id),
    CONSTRAINT ck_deliveries_fee     CHECK (delivery_fee >= 0),
    CONSTRAINT ck_deliveries_size    CHECK (package_size IN ('SMALL', 'MEDIUM', 'LARGE')),
    CONSTRAINT ck_deliveries_status  CHECK (status IN (
        'REQUESTED', 'AWAITING_DRIVER_RESPONSE', 'ACCEPTED', 'IN_TRANSIT',
        'DELIVERED', 'COMPLETED', 'REJECTED', 'EXPIRED', 'CANCELLED', 'DISPUTED'))
);

CREATE INDEX idx_deliveries_sender   ON deliveries (sender_id);
CREATE INDEX idx_deliveries_receiver ON deliveries (receiver_id);
CREATE INDEX idx_deliveries_driver   ON deliveries (driver_id);
CREATE INDEX idx_deliveries_status   ON deliveries (status);
CREATE INDEX idx_locations_point ON locations USING GIST (point);