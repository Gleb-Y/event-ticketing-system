package kz.eventticketing.booking.persistence;

import java.util.Optional;
import java.util.UUID;
import kz.eventticketing.booking.domain.Booking;
import kz.eventticketing.booking.domain.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    /** Loads the booking together with its seats in one query (no N+1). */
    @EntityGraph(attributePaths = "seats")
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findWithSeatsById(@Param("id") UUID id);

    /** List endpoints return summaries without seats, so the seat collection is never loaded (no N+1). */
    Page<Booking> findByUserId(UUID userId, Pageable pageable);

    @Query("""
            select b from Booking b
            where (:status is null or b.status = :status)
              and (:eventId is null or b.eventId = :eventId)
            """)
    Page<Booking> search(@Param("status") BookingStatus status,
                         @Param("eventId") UUID eventId,
                         Pageable pageable);
}
