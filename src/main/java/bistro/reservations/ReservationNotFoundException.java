package bistro.reservations;

public class ReservationNotFoundException extends RuntimeException {
    public ReservationNotFoundException( String reservationCode ) {
        super("No existe una reserva con ese código: " + reservationCode);
    }
}
