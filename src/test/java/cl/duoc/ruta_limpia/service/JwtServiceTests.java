package cl.duoc.ruta_limpia.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTests {
    @Test
    void requiereSecretoCuandoSeActivaLaConfiguracionDeProduccion() {
        assertThatThrownBy(() -> new JwtService("", true, 3_600_000))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }
}
