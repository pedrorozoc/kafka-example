package bistro.tables.service;

import bistro.reservations.events.ReservationCreated;
import bistro.tables.events.TableAssigned;
import bistro.tables.events.TableUnavailable;
import bistro.tables.idempotency.ProcessedEvent;
import bistro.tables.idempotency.ProcessedEventrepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@Slf4j
@RequiredArgsConstructor

public class ReservationCreatedListener {
    private final TableCatalog tableCatalog;

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ProcessedEventrepository processedEventrepository;

    @KafkaListener(topics = "reservation-created" , groupId = "tables")
    public void onReservationCreated(ReservationCreated event) {

        if(processedEventrepository.existsById(event.reservationId())){
            log.info("Reserva {} ya procesada, se ignora el evento repetido", event.reservationId());
            return;
        }

        tableCatalog.assignTableFor(event.partySize()).ifPresentOrElse(
                table -> {
                    log.info("Reserva {} -> mesa {} (ID {}, {} lugares) asignada",
                            event.reservationId(), table.getTableNumber(), table.getId(), table.getCapacity());
                    TableAssigned assigned=new TableAssigned(
                            event.reservationId(),
                            table.getId(),
                            table.getTableNumber(),
                            LocalDateTime.now()
                    );
                    kafkaTemplate.send("table-assigned", String.valueOf(event.reservationId()),assigned);
                },
                ()-> {
                    log.info("Reserva {} -> sin mesa para {} personas",
                            event.reservationId(), event.partySize());
                    TableUnavailable unavailable=new TableUnavailable(
                            event.reservationId(),
                            "Sin mesa disponible para "+ event.partySize()+" personas",
                            LocalDateTime.now()
                    );
                    kafkaTemplate.send("table-unavailable", String.valueOf(event.reservationId()),unavailable);
                }
        );
        processedEventrepository.save(new ProcessedEvent(event.reservationId()));
    }
}
