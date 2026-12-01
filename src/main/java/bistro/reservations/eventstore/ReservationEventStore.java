package bistro.reservations.eventstore;

import bistro.reservations.model.Reservation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class ReservationEventStore {
    private final StoredEventRepository repository;

    private final JsonMapper jsonMapper;

    public Long nextReservationId() {
        return repository.getNextReservationId();
    }

    public void append(UUID reservationId, ReservationEvent event){
        StoredEvent row= StoredEvent.builder()
                . reservationId(reservationId)
                .eventType(event.getClass().getSimpleName())
                .data(jsonMapper.writeValueAsString(event))
                .occurredAt(LocalDateTime.now())
                .build();
        repository.save(row);
    }
    public Reservation load(UUID reservationId){
        List<ReservationEvent> events=repository.findByReservationIdOrderByIdAsc(reservationId)
                .stream()
                .map(this::toEvent)
                .toList();
        return Reservation.rebuild(events);
    }

    private ReservationEvent toEvent(StoredEvent storedEvent){
        return switch (storedEvent.getEventType()){
            case "Created" -> jsonMapper.readValue(storedEvent.getData(), ReservationEvent.Created.class);
            case "Confirmed" ->jsonMapper.readValue(storedEvent.getData(), ReservationEvent.Confirmed.class);
            case "Rejected" ->jsonMapper.readValue(storedEvent.getData(), ReservationEvent.Rejected.class);
            case "Cancelled" ->jsonMapper.readValue(storedEvent.getData(), ReservationEvent.Cancelled.class);
            default -> throw new IllegalArgumentException("Unknown event type: "+ storedEvent.getEventType());
        };
    }
}
