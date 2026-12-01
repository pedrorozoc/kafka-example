package bistro.reservations.events;

import java.time.LocalDateTime;
import java.util.UUID;

public record ReservationConfirmatedV2(
    UUID reservationId,
    String customerEmail,
    String customerName,
    String assignedTable,
    LocalDateTime reservationTime,
    LocalDateTime occurredAt
){
}
