package bistro.reservations.service;

import bistro.reservations.events.ReservationCancelled;
import bistro.reservations.events.ReservationConfirmated;
import bistro.reservations.events.ReservationCreated;
import bistro.reservations.events.ReservationRejected;
import bistro.reservations.history.ReservationStateChanged;
import bistro.reservations.model.*;
import bistro.reservations.outbox.OutboxMessage;
import bistro.reservations.outbox.OutboxRepository;
import bistro.reservations.outbox.OutboxStatus;
import bistro.reservations.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
@Slf4j
public class CreateReservationService {
    private final ReservationRepository reservations;
    //Herramienta de spring para enviar a kafka
    private final KafkaTemplate<String, Object>  kafkaTemplate;
    private final ApplicationEventPublisher publisher;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final JsonMapper jsonMapper;
    private final OutboxRepository  outboxRepository;

    @Transactional
    public void confirm(UUID reservationId, Long tableId, String tableNumber) {
        Reservation reservation= reservations.findById(reservationId)
                .orElseThrow(()-> new IllegalArgumentException(
                        "Reserva no encontrada: "+ reservationId
                ));
        ReservationStatus previousStatus=reservation.getStatus();

        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setAssignedTableId(tableId);
        reservations.save(reservation);

        log.info("Reserva {} confirmada con mesa {}", reservation.getId(),tableNumber);

        ReservationConfirmated confirmated=new ReservationConfirmated(
                reservationId,reservation.getCustomerEmail()
                ,reservation.getCustomerName()
                ,tableNumber,reservation.getReservationTime()
                ,LocalDateTime.now()
        );

        kafkaTemplate.send("reservation-confirmed", String.valueOf(reservation.getId()), confirmated);

        applicationEventPublisher.publishEvent(new ReservationStateChanged(
                reservation.getId(),
                previousStatus,
                reservation.getStatus(),
                LocalDateTime.now()
        ));

    }



    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Reservation create(String name, String email, LocalDateTime reservationTime, Integer partySize) {
        Reservation reservation = new Reservation(name, email, reservationTime, partySize);

        var saved=reservations.save(reservation);

        //construimos el evento, pues la reserva ya se guardó
        //ya pasó el evento. Ahora lo vamos a enviar
        ReservationCreated event = new ReservationCreated(
                saved.getId(),
                saved.getPartySize(),
                LocalDateTime.now()
        );
        //Enviar el evento al tópico y con el key que corresponde
        // comentamos el envío a kafka porque se implementará el patrón
        //outbox que escribirá el mensaje en la bandeja de salida (Outbox)
        //kafkaTemplate.send("reservation-created",String.valueOf(saved.getId()),event);
        String payload = jsonMapper.writeValueAsString(event);
        OutboxMessage outboxMessage = OutboxMessage.builder()
                .topic("reservation-created")
                .messageKey(String.valueOf(saved.getId()))
                .payload(payload)
                .status(OutboxStatus.PENDING)
        .build();
        outboxRepository.save(outboxMessage);

        applicationEventPublisher.publishEvent(new ReservationStateChanged(
            saved.getId(),
null,
            ReservationStatus.PENDING,
            LocalDateTime.now()
        ));
        return saved;
    }

    @Transactional
    public void reject(UUID reservationId, String reason) {
        Reservation reservation=reservations.findById(reservationId)
                .orElseThrow(()-> new IllegalArgumentException("Reserva no encontrada: " + reservationId));

        ReservationStatus previousStatus=reservation.getStatus();
        reservation.setStatus(ReservationStatus.REJECTED);
        reservations.save(reservation);
        log.info("Reserva {} rejecida con mesa {}", reservation.getId(), reason);
        ReservationRejected event = new ReservationRejected(
                reservationId,reservation.getCustomerEmail(),
                reason,
                LocalDateTime.now()
        );
        kafkaTemplate.send("reservation-rejected", String.valueOf(reservation.getId()), event);
        applicationEventPublisher.publishEvent(new ReservationStateChanged(
                reservation.getId(),
                previousStatus,
                reservation.getStatus(),
                LocalDateTime.now()
        ));
    }

    @Transactional
    public void cancel(UUID reservationId) {
        Reservation reservation=reservations.findById(reservationId)
                .orElseThrow(()-> new IllegalArgumentException("Reserva no encontrada: " + reservationId));

        ReservationStatus previousStatus=reservation.getStatus();

        if( previousStatus==ReservationStatus.REJECTED ||previousStatus==ReservationStatus.CANCELLED){
            throw new IllegalStateException("No se puede cancelar una reserva que ya está en estado "+ previousStatus);
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        reservations.save(reservation);
        log.info("Reserva {} cancelada", reservation.getId());
        ReservationCancelled reservationCancelled   =new ReservationCancelled(
                reservation.getId(),
                reservation.getCustomerEmail(),
                LocalDateTime.now()
        );
        kafkaTemplate.send("reservation-cancelled", String.valueOf(reservation.getId()), reservationCancelled);
        applicationEventPublisher.publishEvent(new ReservationStateChanged(
                reservation.getId(),
                previousStatus,
                reservation.getStatus(),
                LocalDateTime.now()
        ));
    }
}
