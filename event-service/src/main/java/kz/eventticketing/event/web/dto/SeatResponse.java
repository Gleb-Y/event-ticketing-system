package kz.eventticketing.event.web.dto;

import java.util.UUID;
import kz.eventticketing.event.domain.model.SeatStatus;

public record SeatResponse(
        UUID id,
        String seatNumber,
        MoneyResponse price,
        SeatStatus status) {
}
