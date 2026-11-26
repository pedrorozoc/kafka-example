package bistro.reservations.history;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j

public class ReservationHistoryListener {
        @EventListener
        public void onReservationStateChanged(ReservationStateChanged event){
            String previous = event.previousStatus()==null ? "nueva":event.previousStatus().name();

            log.info("historial de {}: {} → {} (en el mismo proceso, sin kafka)",
                    event.reservationId(),previous,event.newStatus());
        }
}
