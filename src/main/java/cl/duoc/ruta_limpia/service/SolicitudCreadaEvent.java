package cl.duoc.ruta_limpia.service;

import java.time.Instant;

public record SolicitudCreadaEvent(
        Long solicitudId,
        Instant creadaEn,
        String comuna,
        String tipoBasura) {
}
