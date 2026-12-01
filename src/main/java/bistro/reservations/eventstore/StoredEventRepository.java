package bistro.reservations.eventstore;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface StoredEventRepository extends JpaRepository<StoredEvent,Long> {
    List<StoredEvent> findByReservationIdOrderByIdAsc(UUID reservationId);


    @Query(value = "SELECT nextval('reservation_id_seq')", nativeQuery = true)
    Long getNextReservationId();
}
