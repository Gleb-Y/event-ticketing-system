package kz.eventticketing.event.domain.model;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;

@Entity
@Table(name = "seats")
public class Seat {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(name = "seat_number", nullable = false, length = 100)
    private String seatNumber;

    @Embedded
    @AttributeOverrides({
            @AttributeOverride(name = "amount", column = @Column(name = "price_amount", nullable = false, precision = 19, scale = 4)),
            @AttributeOverride(name = "currency", column = @Column(name = "price_currency", nullable = false, length = 3))
    })
    private Money price;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SeatStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    protected Seat() {
    }

    public Seat(String seatNumber, Money price) {
        this.seatNumber = seatNumber;
        this.price = price;
        this.status = SeatStatus.AVAILABLE;
    }

    void setEvent(Event event) {
        this.event = event;
    }

    public void reserve() {
        if (status != SeatStatus.AVAILABLE) {
            throw new IllegalStateException("Seat is not available");
        }
        status = SeatStatus.RESERVED;
    }

    public void confirmBooking() {
        if (status != SeatStatus.RESERVED) {
            throw new IllegalStateException("Only a reserved seat can be booked");
        }
        status = SeatStatus.BOOKED;
    }

    public void release() {
        if (status == SeatStatus.AVAILABLE) {
            return;
        }
        if (status != SeatStatus.RESERVED) {
            throw new IllegalStateException("Only a reserved seat can be released");
        }
        status = SeatStatus.AVAILABLE;
    }

    public UUID getId() {
        return id;
    }

    public String getSeatNumber() {
        return seatNumber;
    }

    public Money getPrice() {
        return price;
    }

    public SeatStatus getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }

    public Event getEvent() {
        return event;
    }
}
