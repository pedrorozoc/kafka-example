package bistro.reservations.model;

import bistro.reservations.eventstore.ReservationEvent;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.Data;
import lombok.Getter;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
public class Reservation{

    private UUID reservationCode;
    private String customerName;
    private String customerEmail;
    private LocalDateTime reservationTime;
    private Integer partySize;
    private ReservationStatus status;
    private Long assignedTableId;
    private String tableNumber;

    private void apply(ReservationEvent event){
        switch (event){
            case ReservationEvent.Created e -> {
                this.reservationCode = e.reservationId();
                this.customerName = e.customerName();
                this.customerEmail = e.customerEmail();
                this.reservationTime = e.reservationTime();
                this.partySize = e.partySize();
                this.status = ReservationStatus.PENDING;
            }
            case ReservationEvent.Confirmed e -> {
                this.assignedTableId = e.tableId();
                this.tableNumber = e.tableNumber();
                this.status = ReservationStatus.CONFIRMED;
            }
            case ReservationEvent.Rejected e -> {
                this.status = ReservationStatus.REJECTED;
            }
            case ReservationEvent.Cancelled e -> {
                this.status = ReservationStatus.CANCELLED;
            }
        }
    }
    public static Reservation rebuild(List<ReservationEvent> events){
        Reservation reservation = new Reservation();
        events.forEach(reservation::apply);
        return reservation;
    }
}
