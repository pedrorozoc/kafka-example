package bistro.notifications.service;

import bistro.shared.NonRetryableException;
import jakarta.mail.SendFailedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class NotificationService {

    private final JavaMailSender mailSender;
    private static final String REJECTED_ADDRESS="rechazado@bistro.test";

    public void notifyConfirmed(String to, UUID reservationCode, String customerName, String tableNumber){
        String saludo=customerName!=null? "Hola "+customerName+",\n\n":"Hola,\n\n";
        SimpleMailMessage msg= new SimpleMailMessage();
        msg.setTo(to);
        msg.setSubject("Tu reserva " + reservationCode +" está confirmada");
        msg.setText(saludo + "Te asignamos la mesa "+tableNumber +". Te esperamos!. ");

        try{
            sendEmail(msg);
            log.info("Aviso de Confirmación enviado a {} (reserva{})", to, reservationCode);
        }catch(MailSendException e){
            boolean permanentlyRejected= Arrays.stream(e.getMessageExceptions())
                    .anyMatch(ex-> ex instanceof SendFailedException);
            if (permanentlyRejected){
                log.warn("Rechazo de forma definitiva: {}. No se reintenta.",to);
                throw new NonRetryableException("Rechazo de forma definitiva: "+to,e);
            }
            throw e;

        }

        //log.info("Aviso de Confirmación enviado a {} (reserva{})", to, reservationCode);
    }

    public void notifyCancelled(String to, UUID reservationId){

        SimpleMailMessage msg= new SimpleMailMessage();
        msg.setTo(to);
        msg.setSubject("Tu reserva "+ reservationId + " fue cancelada");
        msg.setText("Tu reserva "+ reservationId + " fue cancelada. Te esperamos en otra ocasión.");

        mailSender.send(msg);
        log.info("Aviso de Cancelación enviado a {} (reserva{})", to, reservationId);

    }

    public void notifyRejected(String to, UUID reservatiionCode, String reason){

        SimpleMailMessage msg= new SimpleMailMessage();
        msg.setTo(to);
        msg.setSubject("Tu reserva "+ reservatiionCode + "fue rechazada");
        msg.setText("Tu reserva "+ reservatiionCode + "fue rechazada debido a que "+ reason);

        mailSender.send(msg);
        log.info("Aviso de Rechazo enviado a {} (reserva{})", to, reservatiionCode);

    }

    private void sendEmail(SimpleMailMessage msg) {
        String [] recipients=msg.getTo();

        if(recipients!=null && recipients.length>0 && REJECTED_ADDRESS.equalsIgnoreCase(recipients[0])){
            SendFailedException rejectedException=new SendFailedException("Simulated rejection for testing purposes");
            throw new MailSendException(Map.of((Object)msg,(Exception) rejectedException));

        }
        mailSender.send(msg);
    }

}
