package cl.duoc.ruta_limpia.service;

import cl.duoc.ruta_limpia.model.Flota;
import cl.duoc.ruta_limpia.repository.FlotaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FlotaService {
    private final FlotaRepository flotaRepository;

    public FlotaService(FlotaRepository flotaRepository) {
        this.flotaRepository = flotaRepository;
    }

    @Transactional(readOnly = true)
    public List<Flota> listar() {
        return flotaRepository.findAll();
    }
}
