package cl.duoc.ruta_limpia.repository;

import cl.duoc.ruta_limpia.model.ComunaCamion;
import cl.duoc.ruta_limpia.model.Flota;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FlotaRepository extends JpaRepository<Flota, Long> {
    Optional<Flota> findByComuna(ComunaCamion comuna);
}
