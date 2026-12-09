package kz.eventticketing.event.persistence;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import jakarta.persistence.criteria.Predicate;
import kz.eventticketing.event.domain.model.Event;
import kz.eventticketing.event.domain.model.EventStatus;
import org.springframework.data.jpa.domain.Specification;

public final class EventSpecifications {

    private EventSpecifications() {
    }

    public static Specification<Event> publishedEvents(
            String title,
            String venue,
            Instant fromDate,
            Instant toDateExclusive) {
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(builder.equal(root.get("status"), EventStatus.PUBLISHED));

            if (title != null) {
                predicates.add(builder.like(
                        builder.lower(root.get("title")),
                        "%" + title.toLowerCase(Locale.ROOT) + "%"));
            }
            if (venue != null) {
                predicates.add(builder.like(
                        builder.lower(root.get("venue")),
                        "%" + venue.toLowerCase(Locale.ROOT) + "%"));
            }
            if (fromDate != null) {
                predicates.add(builder.greaterThanOrEqualTo(root.<Instant>get("startsAt"), fromDate));
            }
            if (toDateExclusive != null) {
                predicates.add(builder.lessThan(root.<Instant>get("startsAt"), toDateExclusive));
            }

            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<Event> organizerEvents(UUID organizerId, EventStatus status) {
        return (root, query, builder) -> builder.and(
                builder.equal(root.get("organizerId"), organizerId),
                builder.equal(root.get("status"), status));
    }
}
