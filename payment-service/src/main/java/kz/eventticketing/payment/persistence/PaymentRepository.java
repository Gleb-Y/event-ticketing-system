package kz.eventticketing.payment.persistence;

import java.util.Optional;
import java.util.UUID;
import kz.eventticketing.payment.domain.Payment;
import kz.eventticketing.payment.domain.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByBookingId(UUID bookingId);

    @EntityGraph(attributePaths = "transactions")
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findWithTransactionsById(@Param("id") UUID id);

    @Query("""
            select p from Payment p
            where (:status is null or p.status = :status)
              and (:currency is null or p.money.currency = :currency)
            """)
    Page<Payment> search(@Param("status") PaymentStatus status,
                         @Param("currency") String currency,
                         Pageable pageable);
}
