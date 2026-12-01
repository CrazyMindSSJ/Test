package cl.duoc.ruta_limpia.dto;

import cl.duoc.ruta_limpia.model.TipoBasura;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record NuevaSolicitudRequest(
        @NotNull TipoBasura tipoBasura,
        @NotNull @Positive Integer pesoKg) {
}
