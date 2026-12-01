package bistro.reservations.eventstore;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "reservation_events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StoredEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID reservationId;
    private String eventType;

    @Column(columnDefinition = "TEXT")
    private String data;

    private LocalDateTime occurredAt;
}
