package cl.duoc.ruta_limpia.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!aws")
public class LocalSolicitudEventLogger {
    private static final Logger logger = LoggerFactory.getLogger(LocalSolicitudEventLogger.class);

    @EventListener
    public void log(SolicitudCreadaEvent event) {
        logger.info("Solicitud {} creada; SQS no está habilitado fuera del perfil aws", event.solicitudId());
    }
}
