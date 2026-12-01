package bistro.reservations.eventstore;

import java.time.LocalDateTime;
import java.util.UUID;

public sealed interface ReservationEvent {

    record Created(
            UUID reservationId,
            String customerName,
            String customerEmail,
            LocalDateTime reservationTime,
            Integer partySize
    ) implements ReservationEvent {}

    record Confirmed(Long tableId, String tableNumber) implements ReservationEvent {}
    record Rejected(String reason) implements ReservationEvent {}
    record Cancelled() implements ReservationEvent {}
}
