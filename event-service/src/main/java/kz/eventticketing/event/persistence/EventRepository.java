package kz.eventticketing.event.persistence;

import java.util.Optional;
import java.util.UUID;
import kz.eventticketing.event.domain.model.Event;
import kz.eventticketing.event.domain.model.EventStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventRepository extends JpaRepository<Event, UUID>, JpaSpecificationExecutor<Event> {

    @Query("select distinct event from Event event left join fetch event.seats where event.id = :id")
    Optional<Event> findWithSeatsById(@Param("id") UUID id);

    Optional<Event> findByIdAndStatus(UUID id, EventStatus status);
}
