package kz.eventticketing.event.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import kz.eventticketing.event.domain.model.Seat;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatRepository extends JpaRepository<Seat, UUID> {

    List<Seat> findByEvent_IdOrderBySeatNumber(UUID eventId);

    Optional<Seat> findByIdAndEvent_Id(UUID id, UUID eventId);
}
