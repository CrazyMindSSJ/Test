package cl.duoc.ruta_limpia.service;

import cl.duoc.ruta_limpia.model.Camion;
import cl.duoc.ruta_limpia.model.ComunaCamion;
import cl.duoc.ruta_limpia.model.EstadoSolicitud;
import cl.duoc.ruta_limpia.model.Flota;
import cl.duoc.ruta_limpia.model.FlotaCamion;
import cl.duoc.ruta_limpia.model.Solicitud;
import cl.duoc.ruta_limpia.model.TipoBasura;
import cl.duoc.ruta_limpia.model.Usuario;
import cl.duoc.ruta_limpia.model.UsuCliente;
import cl.duoc.ruta_limpia.model.UsuConductor;
import cl.duoc.ruta_limpia.repository.CamionRepository;
import cl.duoc.ruta_limpia.repository.FlotaRepository;
import cl.duoc.ruta_limpia.repository.SolicitudRepository;
import cl.duoc.ruta_limpia.repository.UsuarioRepository;
import cl.duoc.ruta_limpia.repository.UsuClienteRepository;
import cl.duoc.ruta_limpia.repository.UsuConductorRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

@Configuration
public class DemoDataInitializer {
    @Bean
    ApplicationRunner initializeDemoData(
            UsuarioRepository usuarioRepository,
            UsuClienteRepository clienteRepository,
            UsuConductorRepository conductorRepository,
            FlotaRepository flotaRepository,
            CamionRepository camionRepository,
            SolicitudRepository solicitudRepository,
            PasswordEncoder passwordEncoder,
            Environment environment) {
        return args -> {
            if (usuarioRepository.count() > 0) {
                if (isConsoleOrTestProfile(environment)) {
                    ensureConsoleTestAccounts(
                            usuarioRepository,
                            clienteRepository,
                            conductorRepository,
                            flotaRepository,
                            camionRepository,
                            passwordEncoder);
                }
                return;
            }

            Map<ComunaCamion, Flota> flotas = new EnumMap<>(ComunaCamion.class);
            for (ComunaCamion comuna : ComunaCamion.values()) {
                flotas.put(comuna, flotaRepository.save(new Flota(comuna)));
            }

            crearUsuario(usuarioRepository, passwordEncoder, "admin", "Admin1234",
                    "22.222.222-2", "Administradora", "Demo", 35, ComunaCamion.LA_FLORIDA,
                    "Av. Central", 100, "ADMIN");

            UsuCliente[] clientes = new UsuCliente[3];
            ComunaCamion[] comunas = ComunaCamion.values();
            for (int index = 0; index < 3; index++) {
                Usuario usuario = crearUsuario(
                        usuarioRepository, passwordEncoder,
                        "cliente" + (index + 1), "Cliente1234",
                        "11.111.111-" + (index + 1),
                        new String[]{"Ana", "Bruno", "Carla"}[index],
                        new String[]{"Rojas", "Pérez", "Soto"}[index],
                        25 + index, comunas[index],
                        "Calle " + (index + 1), 120 + index, "CLIENTE");
                clientes[index] = clienteRepository.save(new UsuCliente(usuario));
            }

            UsuConductor[] conductores = new UsuConductor[3];
            for (int index = 0; index < 3; index++) {
                Usuario usuario = crearUsuario(
                        usuarioRepository, passwordEncoder,
                        "conductor" + (index + 1), "Conductor1234",
                        "33.333.333-" + (index + 1),
                        new String[]{"Diego", "Elena", "Felipe"}[index],
                        "Conductor", 30 + index, comunas[index],
                        "Ruta " + (index + 1), 20 + index, "CONDUCTOR");
                conductores[index] = conductorRepository.save(new UsuConductor(
                        usuario, "A4", LocalDate.of(2030, 12, 31)));
            }

            Camion[] camiones = new Camion[3];
            for (int index = 0; index < 3; index++) {
                Camion camion = new Camion();
                camion.setPatente("DEMO-0" + (index + 1));
                camion.setCapacidadKg(1000);
                camion.setTipoBasura(TipoBasura.values()[index]);
                camion.setComunaAsignada(comunas[index]);
                camion.setFlota(FlotaCamion.values()[index]);
                camion.setFlotaEntidad(flotas.get(comunas[index]));
                camion.setConductor(conductores[index]);
                camion.setFechaRevisionTecnica(LocalDate.of(2030, 6, 30));
                camion.setRevisionTecnicaVigente(true);
                camion.setFechaEmisionGases(LocalDate.of(2030, 6, 30));
                camion.setEmisionGasesVigente(true);
                camion.setFechaPermisoCirculacion(LocalDate.of(2030, 6, 30));
                camion.setPermisoCirculacionVigente(true);
                camiones[index] = camionRepository.save(camion);
            }

            for (int index = 0; index < 3; index++) {
                Usuario cliente = clientes[index].getUsuario();
                Solicitud solicitud = new Solicitud();
                solicitud.setNombreCliente(cliente.getNombre() + " " + cliente.getApellido());
                solicitud.setDireccionCliente(
                        cliente.getCalle() + " " + cliente.getNumCalle() + ", " + cliente.getComuna().name());
                solicitud.setTipoBasura(TipoBasura.values()[index]);
                solicitud.setPesoKg(100 + (index * 50));
                solicitud.setEstado(EstadoSolicitud.PENDIENTE);
                solicitud.setCliente(clientes[index]);
                solicitud.setFlota(flotas.get(comunas[index]));
                solicitud.setTiempoEsperaMinutos(0);
                solicitudRepository.save(solicitud);
            }
        };
    }

    private boolean isConsoleOrTestProfile(Environment environment) {
        if (environment.acceptsProfiles(Profiles.of("login-console", "test"))) {
            return true;
        }
        return environment.getActiveProfiles().length == 0
                && Arrays.asList(environment.getDefaultProfiles()).contains("login-console");
    }

    private void ensureConsoleTestAccounts(
            UsuarioRepository usuarioRepository,
            UsuClienteRepository clienteRepository,
            UsuConductorRepository conductorRepository,
            FlotaRepository flotaRepository,
            CamionRepository camionRepository,
            PasswordEncoder passwordEncoder) {
        ComunaCamion comuna = ComunaCamion.LA_FLORIDA;
        Flota flota = flotaRepository.findByComuna(comuna)
                .orElseGet(() -> flotaRepository.save(new Flota(comuna)));
        Usuario cliente = usuarioRepository.findByUsernameIgnoreCase("cliente1")
                .orElseGet(() -> crearUsuario(
                        usuarioRepository, passwordEncoder,
                        "cliente1", "Cliente1234",
                        rutDisponible(usuarioRepository, "DEMO-CLI-1"),
                        "Ana", "Rojas", 25, comuna, "Calle 1", 120, "CLIENTE"));
        if (("CLIENTE".equalsIgnoreCase(cliente.getRol()) || "USER".equalsIgnoreCase(cliente.getRol()))
                && !clienteRepository.existsByUsuario_Id(cliente.getId())) {
            clienteRepository.save(new UsuCliente(cliente));
        }

        Usuario conductor = usuarioRepository.findByUsernameIgnoreCase("conductor1")
                .orElseGet(() -> crearUsuario(
                        usuarioRepository, passwordEncoder,
                        "conductor1", "Conductor1234",
                        rutDisponible(usuarioRepository, "DEMO-CON-1"),
                        "Diego", "Conductor", 30, comuna, "Ruta 1", 20, "CONDUCTOR"));
        if ("CONDUCTOR".equalsIgnoreCase(conductor.getRol())) {
            UsuConductor perfilConductor = conductorRepository
                    .findByUsuarioUsernameIgnoreCase("conductor1")
                    .orElseGet(() -> conductorRepository.save(new UsuConductor(
                            conductor, "A4", LocalDate.of(2030, 12, 31))));
            if (camionRepository.findByConductorUsuarioUsernameIgnoreCase("conductor1").isEmpty()) {
                String patente = patenteDemoDisponible(camionRepository);
                Camion camion = new Camion();
                camion.setPatente(patente);
                camion.setCapacidadKg(1000);
                camion.setTipoBasura(TipoBasura.BASURA);
                camion.setComunaAsignada(comuna);
                camion.setFlota(FlotaCamion.LA_FLORIDA);
                camion.setFlotaEntidad(flota);
                camion.setConductor(perfilConductor);
                camion.setFechaRevisionTecnica(LocalDate.of(2030, 6, 30));
                camion.setRevisionTecnicaVigente(true);
                camion.setFechaEmisionGases(LocalDate.of(2030, 6, 30));
                camion.setEmisionGasesVigente(true);
                camion.setFechaPermisoCirculacion(LocalDate.of(2030, 6, 30));
                camion.setPermisoCirculacionVigente(true);
                camionRepository.save(camion);
            }
        }
    }

    private String rutDisponible(UsuarioRepository usuarioRepository, String rutPreferido) {
        if (!usuarioRepository.existsByRutIgnoreCase(rutPreferido)) {
            return rutPreferido;
        }
        return "DEMO-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }

    private String patenteDemoDisponible(CamionRepository camionRepository) {
        String patente = "DEMO-01";
        int consecutivo = 1;
        while (camionRepository.existsById(patente)) {
            patente = "DEMO-TST-" + consecutivo++;
        }
        return patente;
    }

    private Usuario crearUsuario(
            UsuarioRepository repository,
            PasswordEncoder passwordEncoder,
            String username,
            String password,
            String rut,
            String nombre,
            String apellido,
            int edad,
            ComunaCamion comuna,
            String calle,
            int numCalle,
            String rol) {
        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setRut(rut);
        usuario.setNombre(nombre);
        usuario.setApellido(apellido);
        usuario.setEdad(edad);
        usuario.setComuna(comuna);
        usuario.setCalle(calle);
        usuario.setNumCalle(numCalle);
        usuario.setRol(rol);
        return repository.save(usuario);
    }
}
