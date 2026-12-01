package cl.duoc.ruta_limpia.repository;

import cl.duoc.ruta_limpia.model.RechazoSolicitud;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RechazoSolicitudRepository extends JpaRepository<RechazoSolicitud, Long> {
    List<RechazoSolicitud> findAllByConductorUsuarioUsernameIgnoreCase(String username);

    boolean existsBySolicitudIdAndConductorId(Long solicitudId, Long conductorId);

    void deleteAllBySolicitudId(Long solicitudId);

    void deleteAllByConductorUsuarioId(Long usuarioId);
}
