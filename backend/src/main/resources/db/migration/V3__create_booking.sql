CREATE TABLE booking (
    id           BIGINT       NOT NULL AUTO_INCREMENT,
    room_id      BIGINT       NOT NULL,
    booker       VARCHAR(100) NOT NULL,
    purpose      VARCHAR(100) NOT NULL,
    attendees    INT          NOT NULL,
    start_time   DATETIME     NOT NULL,
    end_time     DATETIME     NOT NULL,
    status       VARCHAR(20)  NOT NULL,
    created_at   DATETIME     NOT NULL,
    cancelled_at DATETIME     NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_booking_room FOREIGN KEY (room_id) REFERENCES room (id),
    INDEX idx_booking_room_start (room_id, start_time),
    INDEX idx_booking_booker_start (booker, start_time)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_0900_ai_ci;
