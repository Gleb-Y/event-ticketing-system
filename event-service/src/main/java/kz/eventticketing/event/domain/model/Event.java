package kz.eventticketing.event.domain.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "events")
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "organizer_id", nullable = false)
    private UUID organizerId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private String venue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EventStatus status;

    @OneToMany(mappedBy = "event", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Seat> seats = new ArrayList<>();

    protected Event() {
    }

    public Event(UUID organizerId, String title, String description, Instant startsAt, String venue) {
        this.organizerId = organizerId;
        this.title = title;
        this.description = description;
        this.startsAt = startsAt;
        this.venue = venue;
        this.status = EventStatus.DRAFT;
    }

    public void addSeat(Seat seat) {
        seats.add(seat);
        seat.setEvent(this);
    }

    public void update(String title, String description, Instant startsAt, String venue) {
        this.title = title;
        this.description = description;
        this.startsAt = startsAt;
        this.venue = venue;
    }

    public void publish() {
        if (seats.isEmpty()) {
            throw new IllegalStateException("An event without seats cannot be published");
        }
        if (status != EventStatus.DRAFT) {
            throw new IllegalStateException("Only a draft event can be published");
        }
        status = EventStatus.PUBLISHED;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOrganizerId() {
        return organizerId;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public String getVenue() {
        return venue;
    }

    public EventStatus getStatus() {
        return status;
    }

    public List<Seat> getSeats() {
        return Collections.unmodifiableList(seats);
    }
}
