package bistro.reservations.service;

import bistro.reservations.controller.CreatedReservationResponse;
import bistro.reservations.events.*;
import bistro.reservations.eventstore.ReservationEvent;
import bistro.reservations.eventstore.ReservationEventStore;
import bistro.reservations.history.ReservationStateChanged;
import bistro.reservations.model.*;
import bistro.reservations.outbox.OutboxMessage;
import bistro.reservations.outbox.OutboxRepository;
import bistro.reservations.outbox.OutboxStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly=true)
@Slf4j
public class CreateReservationService {
    private final ReservationEventStore eventStore;
    //Herramienta de spring para enviar a kafka
    private final KafkaTemplate<String, Object>  kafkaTemplate;
    private final ApplicationEventPublisher publisher;
    private final ApplicationEventPublisher applicationEventPublisher;
    private final JsonMapper jsonMapper;
    private final OutboxRepository  outboxRepository;

    @Transactional
    public void confirm(UUID reservationId, Long tableId, String tableNumber) {
        Reservation reservation= eventStore.load(reservationId);

        if(reservation.getReservationCode()==null){
            throw new IllegalArgumentException("Reserva no encontrada: " + reservationId);
        }

        ReservationStatus previousStatus=reservation.getStatus();

        eventStore.append(reservationId,
                new ReservationEvent.Confirmed(
                    tableId,
                    tableNumber
        ));




        log.info("Reserva {} confirmada con mesa {}", reservation.getReservationCode(),tableNumber);





        ReservationConfirmatedV2 confirmatedV2 = new ReservationConfirmatedV2(
                reservation.getReservationCode(),
                reservation.getCustomerEmail(),
                reservation.getCustomerName(),
                tableNumber,
                reservation.getReservationTime(),
                LocalDateTime.now()
        );

        kafkaTemplate.send("reservation-confirmed-v2", String.valueOf(reservation.getReservationCode()), confirmatedV2);

        applicationEventPublisher.publishEvent(new ReservationStateChanged(
                reservation.getReservationCode(),
                previousStatus,
                reservation.getStatus(),
                LocalDateTime.now()
        ));

    }



    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CreatedReservationResponse create(String name, String email, LocalDateTime reservationTime, Integer partySize) {
        Long reservationId=eventStore.nextReservationId();
        String  reservationCode=UUID.randomUUID().toString();

        ReservationEvent.Created created= new ReservationEvent.Created(
                UUID.fromString(reservationCode),
                name,
                email,
                reservationTime,
                partySize
        );
        eventStore.append(UUID.fromString(reservationCode), created);

        //construimos el evento, pues la reserva ya se guardó
        //ya pasó el evento. Ahora lo vamos a enviar
        ReservationCreated event = new ReservationCreated(
                UUID.fromString(reservationCode),
                partySize,
                LocalDateTime.now()
        );

        //Enviar el evento al tópico y con el key que corresponde
        // comentamos el envío a kafka porque se implementará el patrón
        //outbox que escribirá el mensaje en la bandeja de salida (Outbox)
        //kafkaTemplate.send("reservation-created",String.valueOf(saved.getId()),event);
        String payload = jsonMapper.writeValueAsString(event);
        OutboxMessage outboxMessage = OutboxMessage.builder()
                .topic("reservation-created")
                .messageKey(String.valueOf(UUID.fromString(reservationCode)))
                .payload(payload)
                .status(OutboxStatus.PENDING)
        .build();
        outboxRepository.save(outboxMessage);

        applicationEventPublisher.publishEvent(new ReservationStateChanged(
            UUID.fromString(reservationCode),
null,
            ReservationStatus.PENDING,
            LocalDateTime.now()
        ));
        return new CreatedReservationResponse(
                UUID.fromString(reservationCode),
                ReservationStatus.PENDING
        );
    }

    @Transactional
    public void reject(UUID reservationId, String reason) {

        Reservation reservation= eventStore.load(reservationId);

        if(reservation.getReservationCode()==null){
            throw new IllegalArgumentException("Reserva no encontrada: " + reservationId);
        }

        ReservationStatus previousStatus=reservation.getStatus();

        eventStore.append(reservationId,
                new ReservationEvent.Rejected(
                        reason
                )
        );
        log.info("Reserva {} rechazada por {}", reservation.getReservationCode(),reason);

        ReservationRejected event = new ReservationRejected(
                reservationId,reservation.getCustomerEmail(),
                reason,
                LocalDateTime.now()
        );

        kafkaTemplate.send("reservation-rejected", String.valueOf(reservation.getReservationCode()), event);
        applicationEventPublisher.publishEvent(new ReservationStateChanged(
                reservation.getReservationCode(),
                previousStatus,
                reservation.getStatus(),
                LocalDateTime.now()
        ));
    }

    @Transactional
    public void cancel(UUID reservationId) {
        Reservation reservation= eventStore.load(reservationId);

        if(reservation.getReservationCode()==null){
            throw new IllegalArgumentException("Reserva no encontrada: " + reservationId);
        }

        ReservationStatus previousStatus=reservation.getStatus();

        if( previousStatus==ReservationStatus.REJECTED ||previousStatus==ReservationStatus.CANCELLED){
            throw new IllegalStateException("No se puede cancelar una reserva que ya está en estado "+ previousStatus);
        }

        eventStore.append(reservationId,new ReservationEvent.Cancelled());

        log.info("Reserva {} cancelada", reservation.getReservationCode());
        ReservationCancelled reservationCancelled   =new ReservationCancelled(
                reservation.getReservationCode(),
                reservation.getCustomerEmail(),
                LocalDateTime.now()
        );
        kafkaTemplate.send("reservation-cancelled", String.valueOf(reservation.getReservationCode()), reservationCancelled);
        applicationEventPublisher.publishEvent(new ReservationStateChanged(
                reservation.getReservationCode(),
                previousStatus,
                reservation.getStatus(),
                LocalDateTime.now()
        ));
    }
}
