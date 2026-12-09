package kz.eventticketing.event.application;

import kz.eventticketing.event.domain.model.Money;

public record SeatInput(String seatNumber, Money price) {
}
