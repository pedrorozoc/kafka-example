package bistro.reservations.service;

import bistro.reservations.ReservationNotFoundException;
import bistro.reservations.eventstore.ReservationEventStore;
import bistro.reservations.model.Reservation;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class GetReservationStatusService {
    private static final Pattern UUID_FORMAT = Pattern.compile(
            "[0-9a-fA-F]{8}(?:-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}");


    private final ReservationEventStore eventStore;


    @Transactional(readOnly = true)
    public Reservation findByCode(String code) {
        if (!UUID_FORMAT.matcher(code).matches()) {
            throw new ReservationNotFoundException(code);
        }


        Reservation reservation = eventStore.load(UUID.fromString(code));

        if(reservation.getReservationCode() == null){
            throw new ReservationNotFoundException(code);
        }


        return reservation;
    }
}
