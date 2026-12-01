package cl.duoc.ruta_limpia.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

@Component
@Profile("aws")
public class AwsSolicitudEventPublisher {
    private static final Logger logger = LoggerFactory.getLogger(AwsSolicitudEventPublisher.class);

    private final SqsClient sqsClient;
    private final String queueUrl;

    public AwsSolicitudEventPublisher(
            SqsClient sqsClient,
            @Value("${aws.sqs.solicitudes-queue-url}") String queueUrl) {
        this.sqsClient = sqsClient;
        this.queueUrl = queueUrl;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(SolicitudCreadaEvent event) {
        try {
            String message = "{\"solicitudId\":" + event.solicitudId()
                    + ",\"creadaEn\":\"" + event.creadaEn()
                    + "\",\"comuna\":\"" + event.comuna()
                    + "\",\"tipoBasura\":\"" + event.tipoBasura() + "\"}";
            sqsClient.sendMessage(SendMessageRequest.builder()
                    .queueUrl(queueUrl)
                    .messageBody(message)
                    .build());
        } catch (RuntimeException exception) {
            logger.error("No se pudo enviar a SQS el evento para la solicitud {}", event.solicitudId(), exception);
            throw exception;
        }
    }
}
