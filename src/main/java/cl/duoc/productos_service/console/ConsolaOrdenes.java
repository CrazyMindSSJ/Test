package cl.duoc.productos_service.console;

import cl.duoc.productos_service.dto.CamionRequest;
import cl.duoc.productos_service.dto.NuevaSolicitudRequest;
import cl.duoc.productos_service.dto.OrdenRequest;
import cl.duoc.productos_service.dto.RegistroRequest;
import cl.duoc.productos_service.model.EstadoOrden;
import cl.duoc.productos_service.model.Camion;
import cl.duoc.productos_service.model.ComunaCamion;
import cl.duoc.productos_service.model.FlotaCamion;
import cl.duoc.productos_service.model.Orden;
import cl.duoc.productos_service.model.Solicitud;
import cl.duoc.productos_service.model.TipoBasura;
import cl.duoc.productos_service.model.Usuario;
import cl.duoc.productos_service.model.UsuConductor;
import cl.duoc.productos_service.service.AuthService;
import cl.duoc.productos_service.service.CamionService;
import cl.duoc.productos_service.service.OrdenService;
import cl.duoc.productos_service.service.SolicitudService;
import org.jline.reader.LineReaderBuilder;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;
import org.springframework.boot.CommandLineRunner;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.context.annotation.Profile;
import org.springframework.web.server.ResponseStatusException;

import java.io.Console;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Scanner;
import java.util.function.Function;

@Component
@Profile("console")
@Order(Ordered.LOWEST_PRECEDENCE)
public class ConsolaOrdenes implements CommandLineRunner {
    private final AuthService authService;
    private final OrdenService ordenService;
    private final CamionService camionService;
    private final SolicitudService solicitudService;
    private final Function<String, String> passwordReader;

    @Autowired
    public ConsolaOrdenes(
            AuthService authService,
            OrdenService ordenService,
            CamionService camionService,
            SolicitudService solicitudService) {
        this(authService, ordenService, camionService, solicitudService, ConsolaOrdenes::leerClaveOculta);
    }

    public ConsolaOrdenes(
            AuthService authService,
            OrdenService ordenService,
            CamionService camionService,
            SolicitudService solicitudService,
            Function<String, String> passwordReader) {
        this.authService = authService;
        this.ordenService = ordenService;
        this.camionService = camionService;
        this.solicitudService = solicitudService;
        this.passwordReader = passwordReader;
    }

    @Override
    public void run(String... args) {
        Scanner scanner = new Scanner(System.in);
        while (true) {
            Optional<Usuario> usuario = iniciarSesion(scanner);
            if (usuario.isEmpty()) {
                return;
            }

            Usuario autenticado = usuario.get();
            boolean continuar = switch (autenticado.getRol().toUpperCase(Locale.ROOT)) {
                case "ADMIN" -> mostrarMenuAdmin(scanner, autenticado);
                case "CONDUCTOR" -> mostrarMenuConductor(scanner, autenticado.getUsername());
                default -> mostrarMenuUsuario(scanner, autenticado.getUsername());
            };
            if (!continuar) {
                return;
            }
        }
    }

    private Optional<Usuario> iniciarSesion(Scanner scanner) {
        while (true) {
            System.out.println("\n======================================");
            System.out.println("       SISTEMA DE GESTIÓN");
            System.out.println("======================================");
            System.out.println("1. Iniciar sesión");
            System.out.println("2. Registrarme como conductor");
            System.out.println("3. Registrarme como cliente");
            System.out.println("0. Salir");
            System.out.print("Selecciona una opción: ");
            String opcion = leerLinea(scanner);
            if (opcion == null || opcion.equals("0")) {
                return Optional.empty();
            }

            if (opcion.equals("2")) {
                Optional<Usuario> registrado = registrarConductor(scanner);
                if (registrado.isPresent()) {
                    return registrado;
                }
                continue;
            }
            if (opcion.equals("3")) {
                Optional<Usuario> registrado = registrarCliente(scanner);
                if (registrado.isPresent()) {
                    return registrado;
                }
                continue;
            }
            if (!opcion.equals("1")) {
                System.out.println("Opción no válida.");
                continue;
            }

            String username = pedirCampoObligatorio(scanner, "Usuario");
            if (username == null) {
                return Optional.empty();
            }
            String password = passwordReader.apply("Contraseña: ");
            if (password == null) {
                return Optional.empty();
            }

            Optional<Usuario> usuario = authService.autenticar(username, password);
            if (usuario.isPresent()) {
                System.out.println("Sesión iniciada como " + usuario.get().getUsername() + ".");
                return usuario;
            }
            System.out.println("Usuario o contraseña incorrectos. Intenta nuevamente.");
        }
    }

    private Optional<Usuario> registrarConductor(Scanner scanner) {
        System.out.println("\n--- Registro de conductor ---");
        String username = pedirCampoObligatorio(scanner, "Nombre de usuario");
        if (username == null) {
            return Optional.empty();
        }
        String password = pedirClave(false);
        if (password == null) {
            return Optional.empty();
        }
        String tipoLicencia = pedirCampoObligatorio(scanner, "Tipo de licencia");
        if (tipoLicencia == null) {
            return Optional.empty();
        }
        LocalDate vencimiento = pedirVencimientoLicencia(scanner);
        if (vencimiento == null) {
            return Optional.empty();
        }
        try {
            Usuario usuario = authService.crearConductor(username, password, tipoLicencia, vencimiento);
            System.out.println("Cuenta de conductor creada. Sesión iniciada como " + usuario.getUsername() + ".");
            System.out.println("Un administrador debe asignarte un camión antes de aceptar solicitudes.");
            return Optional.of(usuario);
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo registrar: " + exception.getReason());
            return Optional.empty();
        }
    }

    private Optional<Usuario> registrarCliente(Scanner scanner) {
        System.out.println("\n--- Registro de cliente ---");
        String username = pedirCampoObligatorio(scanner, "Nombre de usuario");
        if (username == null) {
            return Optional.empty();
        }
        String password = pedirClave(false);
        if (password == null) {
            return Optional.empty();
        }
        String rut = pedirCampoObligatorio(scanner, "RUT");
        if (rut == null) {
            return Optional.empty();
        }
        String nombre = pedirCampoObligatorio(scanner, "Nombre");
        if (nombre == null) {
            return Optional.empty();
        }
        String apellido = pedirCampoObligatorio(scanner, "Apellido");
        if (apellido == null) {
            return Optional.empty();
        }
        Integer edad = pedirEnteroPositivo(scanner, "Edad");
        if (edad == null) {
            return Optional.empty();
        }
        ComunaCamion comuna = pedirComunaCamion(scanner);
        if (comuna == null) {
            return Optional.empty();
        }
        String calle = pedirCampoObligatorio(scanner, "Calle");
        if (calle == null) {
            return Optional.empty();
        }
        Integer numCalle = pedirEnteroPositivo(scanner, "Número de calle");
        if (numCalle == null) {
            return Optional.empty();
        }

        try {
            Usuario usuario = authService.registrar(new RegistroRequest(
                    username, password, rut, nombre, apellido, edad, comuna, calle, numCalle));
            System.out.println("Cuenta de cliente creada. Sesión iniciada como " + usuario.getUsername() + ".");
            return Optional.of(usuario);
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo registrar: " + exception.getReason());
            return Optional.empty();
        }
    }

    private boolean mostrarMenuUsuario(Scanner scanner, String username) {
        while (true) {
            System.out.println("\n----------- MENÚ DE CLIENTE/USUARIO -----------");
            System.out.println("Usuario: " + username);
            System.out.println("1. Crear solicitud de retiro");
            System.out.println("2. Ver mis solicitudes");
            System.out.println("3. Crear orden");
            System.out.println("4. Listar mis órdenes");
            System.out.println("5. Modificar orden");
            System.out.println("6. Eliminar orden");
            System.out.println("7. Cerrar sesión");
            System.out.println("0. Salir");
            System.out.print("Selecciona una opción: ");
            String opcion = leerLinea(scanner);
            if (opcion == null || opcion.equals("0")) {
                return false;
            }

            switch (opcion) {
                case "1" -> crearSolicitud(scanner, username);
                case "2" -> listarSolicitudes(username);
                case "3" -> crearOrden(scanner, username);
                case "4" -> listarOrdenes(username);
                case "5" -> modificarOrden(scanner, username);
                case "6" -> eliminarOrden(scanner, username);
                case "7" -> {
                    System.out.println("Sesión cerrada.");
                    return true;
                }
                default -> System.out.println("Opción no válida. Selecciona una opción del menú.");
            }
        }
    }

    private void crearSolicitud(Scanner scanner, String username) {
        System.out.println("\n--- Crear solicitud de retiro ---");
        TipoBasura tipoBasura = pedirTipoBasura(scanner);
        if (tipoBasura == null) {
            return;
        }
        Integer pesoKg = pedirEnteroPositivo(scanner, "Peso estimado en kilogramos");
        if (pesoKg == null) {
            return;
        }
        try {
            Solicitud solicitud = solicitudService.crear(
                    username, new NuevaSolicitudRequest(tipoBasura, pesoKg));
            System.out.printf(
                    "Solicitud #%d creada correctamente. Comuna asignada: %s.%n",
                    solicitud.getId(),
                    solicitud.getFlota().getComuna());
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo crear la solicitud: " + exception.getReason());
        }
    }

    private void listarSolicitudes(String username) {
        List<Solicitud> solicitudes = solicitudService.listarPropias(username);
        if (solicitudes.isEmpty()) {
            System.out.println("\nAún no tienes solicitudes creadas.");
            return;
        }
        DateTimeFormatter formatoFecha = DateTimeFormatter
                .ofPattern("dd-MM-yyyy HH:mm")
                .withZone(ZoneId.systemDefault());
        System.out.println("\n--- Mis solicitudes ---");
        for (Solicitud solicitud : solicitudes) {
            String fecha = solicitud.getFechaCreacion() == null
                    ? "sin fecha"
                    : formatoFecha.format(solicitud.getFechaCreacion());
            System.out.printf(
                    "#%d | %s | %d kg | %s | Comuna: %s | Creada: %s%n",
                    solicitud.getId(),
                    solicitud.getTipoBasura(),
                    solicitud.getPesoKg(),
                    solicitud.getEstado(),
                    solicitud.getFlota().getComuna(),
                    fecha);
        }
    }

    private boolean mostrarMenuConductor(Scanner scanner, String username) {
        while (true) {
            System.out.println("\n----------- MENÚ DE CONDUCTOR -----------");
            System.out.println("Conductor: " + username);
            System.out.println("1. Ver solicitudes disponibles de mi flota");
            System.out.println("2. Aceptar una solicitud");
            System.out.println("3. Rechazar una solicitud");
            System.out.println("4. Ver solicitudes asignadas a mi camión");
            System.out.println("5. Finalizar una solicitud");
            System.out.println("6. Cerrar sesión");
            System.out.println("0. Salir");
            System.out.print("Selecciona una opción: ");
            String opcion = leerLinea(scanner);
            if (opcion == null || opcion.equals("0")) {
                return false;
            }

            try {
                switch (opcion) {
                    case "1" -> mostrarSolicitudesConductor(
                            solicitudService.listarDisponibles(username),
                            "No hay solicitudes disponibles para tu flota.");
                    case "2" -> cambiarEstadoSolicitud(scanner, username, true);
                    case "3" -> cambiarEstadoSolicitud(scanner, username, false);
                    case "4" -> mostrarSolicitudesConductor(
                            solicitudService.listarAsignadas(username),
                            "Aún no tienes solicitudes asignadas.");
                    case "5" -> finalizarSolicitud(scanner, username);
                    case "6" -> {
                        System.out.println("Sesión cerrada.");
                        return true;
                    }
                    default -> System.out.println("Opción no válida.");
                }
            } catch (ResponseStatusException exception) {
                System.out.println("No se pudo completar la acción: " + exception.getReason());
            }
        }
    }

    private void mostrarSolicitudesConductor(List<Solicitud> solicitudes, String mensajeVacio) {
        if (solicitudes.isEmpty()) {
            System.out.println(mensajeVacio);
            return;
        }
        System.out.println("\nSolicitudes de tu flota:");
        for (Solicitud solicitud : solicitudes) {
            System.out.printf(
                    "#%d | Cliente: %s | Dirección: %s | %s | %d kg | Estado: %s | Comuna: %s%n",
                    solicitud.getId(),
                    solicitud.getNombreCliente(),
                    solicitud.getDireccionCliente(),
                    solicitud.getTipoBasura(),
                    solicitud.getPesoKg(),
                    solicitud.getEstado(),
                    solicitud.getFlota().getComuna());
        }
    }

    private void cambiarEstadoSolicitud(Scanner scanner, String username, boolean aceptar) {
        String accion = aceptar ? "aceptar" : "rechazar";
        Long id = pedirId(scanner, "Número de solicitud que deseas " + accion);
        if (id == null) {
            return;
        }
        Solicitud solicitud = aceptar
                ? solicitudService.aceptar(id, username)
                : solicitudService.rechazar(id, username);
        if (aceptar) {
            System.out.printf("Solicitud #%d aceptada y asignada a tu camión.%n", solicitud.getId());
        } else {
            System.out.printf(
                    "Solicitud #%d rechazada. Seguirá pendiente para otros conductores.%n",
                    solicitud.getId());
        }
    }

    private void finalizarSolicitud(Scanner scanner, String username) {
        Long id = pedirId(scanner, "Número de solicitud que deseas finalizar");
        if (id == null) {
            return;
        }
        Solicitud solicitud = solicitudService.completar(id, username);
        System.out.printf("Solicitud #%d finalizada correctamente.%n", solicitud.getId());
    }

    private boolean mostrarMenuAdmin(Scanner scanner, Usuario admin) {
        while (true) {
            System.out.println("\n----------- ADMINISTRACIÓN -----------");
            System.out.println("Administrador: " + admin.getUsername());
            System.out.println("1. Administrar usuarios");
            System.out.println("2. Administrar camiones");
            System.out.println("3. Cerrar sesión");
            System.out.println("0. Salir");
            System.out.print("Selecciona una opción: ");
            String opcion = leerLinea(scanner);
            if (opcion == null || opcion.equals("0")) {
                return false;
            }
            switch (opcion) {
                case "1" -> administrarUsuarios(scanner, admin.getId());
                case "2" -> administrarCamiones(scanner);
                case "3" -> {
                    System.out.println("Sesión cerrada.");
                    return true;
                }
                default -> System.out.println("Opción no válida.");
            }
        }
    }

    private void administrarUsuarios(Scanner scanner, Long adminId) {
        while (true) {
            System.out.println("\n----------- USUARIOS -----------");
            System.out.println("1. Listar usuarios");
            System.out.println("2. Crear usuario");
            System.out.println("3. Editar usuario");
            System.out.println("4. Eliminar usuario");
            System.out.println("0. Volver");
            System.out.print("Selecciona una opción: ");
            String opcion = leerLinea(scanner);
            if (opcion == null || opcion.equals("0")) {
                return;
            }
            switch (opcion) {
                case "1" -> listarUsuarios();
                case "2" -> crearUsuario(scanner);
                case "3" -> editarUsuario(scanner, adminId);
                case "4" -> eliminarUsuario(scanner, adminId);
                default -> System.out.println("Opción no válida.");
            }
        }
    }

    private void listarUsuarios() {
        System.out.println("\n--- Usuarios registrados ---");
        List<Usuario> usuarios = authService.listarTodos();
        if (usuarios.isEmpty()) {
            System.out.println("No hay usuarios registrados.");
            return;
        }
        usuarios.forEach(usuario -> System.out.printf(
                "ID: %d | Usuario: %s | Rol: %s%n",
                usuario.getId(), usuario.getUsername(), usuario.getRol()));
    }

    private void crearUsuario(Scanner scanner) {
        System.out.println("\n--- Crear usuario ---");
        String username = pedirCampoObligatorio(scanner, "Nombre de usuario");
        if (username == null) {
            return;
        }
        String password = pedirClave(false);
        if (password == null) {
            return;
        }
        String rol = pedirRol(scanner, true);
        if (rol == null) {
            return;
        }
        try {
            Usuario usuario;
            if ("CONDUCTOR".equals(rol)) {
                String tipoLicencia = pedirCampoObligatorio(scanner, "Tipo de licencia");
                if (tipoLicencia == null) {
                    return;
                }
                LocalDate vencimiento = pedirVencimientoLicencia(scanner);
                if (vencimiento == null) {
                    return;
                }
                usuario = authService.crearConductor(username, password, tipoLicencia, vencimiento);
            } else {
                usuario = authService.crear(username, password, rol);
            }
            System.out.println("Usuario creado con ID " + usuario.getId() + ".");
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo crear el usuario: " + exception.getReason());
        }
    }

    private void editarUsuario(Scanner scanner, Long adminId) {
        System.out.println("\n--- Editar usuario ---");
        Long id = pedirId(scanner, "ID del usuario");
        if (id == null) {
            return;
        }
        Usuario usuario;
        try {
            usuario = authService.buscarPorId(id);
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo encontrar el usuario: " + exception.getReason());
            return;
        }
        System.out.println("Usuario actual: " + usuario.getUsername() + " (" + usuario.getRol() + ")");
        String username = pedirCampoObligatorio(scanner, "Nuevo nombre de usuario");
        if (username == null) {
            return;
        }
        String password = pedirClave(true);
        if (password == null) {
            return;
        }
        String rol = List.of("USER", "CONDUCTOR").contains(usuario.getRol().toUpperCase(Locale.ROOT))
                ? usuario.getRol()
                : pedirRol(scanner, false);
        if (rol == null) {
            return;
        }
        try {
            authService.actualizar(id, username, password, rol, adminId);
            System.out.println("Usuario actualizado.");
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo actualizar el usuario: " + exception.getReason());
        }
    }

    private void eliminarUsuario(Scanner scanner, Long adminId) {
        Long id = pedirId(scanner, "ID del usuario que deseas eliminar");
        if (id == null) {
            return;
        }
        try {
            authService.eliminar(id, adminId);
            System.out.println("Usuario eliminado.");
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo eliminar el usuario: " + exception.getReason());
        }
    }

    private String pedirClave(boolean opcional) {
        while (true) {
            String password = passwordReader.apply(opcional
                    ? "Nueva contraseña (Enter para conservar la actual): "
                    : "Contraseña (mínimo 4 caracteres): ");
            if (password == null) {
                return null;
            }
            if (opcional && password.isEmpty()) {
                return "";
            }
            if (password.length() >= 4 && password.getBytes(StandardCharsets.UTF_8).length <= 72) {
                return password;
            }
            System.out.println("La contraseña debe tener al menos 4 caracteres y máximo 72 bytes UTF-8.");
        }
    }

    private String pedirRol(Scanner scanner, boolean incluirConductor) {
        while (true) {
            System.out.println(incluirConductor
                    ? "Rol: 1. CLIENTE  2. CONDUCTOR  3. ADMIN"
                    : "Rol: 1. CLIENTE  2. ADMIN");
            System.out.print("Selecciona el rol: ");
            String opcion = leerLinea(scanner);
            if (opcion == null) {
                return null;
            }
            if (opcion.equals("1")) {
                return "CLIENTE";
            }
            if (opcion.equals("2")) {
                return incluirConductor ? "CONDUCTOR" : "ADMIN";
            }
            if (incluirConductor && opcion.equals("3")) {
                return "ADMIN";
            }
            System.out.println(incluirConductor ? "Selecciona 1, 2 o 3." : "Selecciona 1 o 2.");
        }
    }

    private void administrarCamiones(Scanner scanner) {
        while (true) {
            System.out.println("\n----------- CAMIONES -----------");
            System.out.println("1. Listar camiones");
            System.out.println("2. Crear camión");
            System.out.println("3. Editar camión");
            System.out.println("4. Eliminar camión");
            System.out.println("5. Asignar conductor a camión");
            System.out.println("0. Volver");
            System.out.print("Selecciona una opción: ");
            String opcion = leerLinea(scanner);
            if (opcion == null || opcion.equals("0")) {
                return;
            }
            switch (opcion) {
                case "1" -> listarCamiones();
                case "2" -> guardarCamion(scanner, null);
                case "3" -> {
                    System.out.print("Patente del camión a editar: ");
                    String patente = leerLinea(scanner);
                    if (patente != null && !patente.isBlank()) {
                        guardarCamion(scanner, patente);
                    }
                }
                case "4" -> eliminarCamion(scanner);
                case "5" -> asignarConductor(scanner);
                default -> System.out.println("Opción no válida.");
            }
        }
    }

    private void listarCamiones() {
        List<Camion> camiones = camionService.listar();
        System.out.println("\n--- Camiones registrados: " + camiones.size() + " ---");
        if (camiones.isEmpty()) {
            System.out.println("No hay camiones registrados.");
            return;
        }
        camiones.forEach(camion -> System.out.printf(
                "Patente: %s | Capacidad: %d kg | Tipo: %s | Comuna: %s | Flota: %s%n",
                camion.getPatente(),
                camion.getCapacidadKg(),
                camion.getTipoBasura(),
                camion.getComunaAsignada(),
                camion.getFlota()));
    }

    private void guardarCamion(Scanner scanner, String patenteExistente) {
        System.out.println(patenteExistente == null ? "\n--- Crear camión ---" : "\n--- Editar camión ---");
        String patente = pedirCampoObligatorio(scanner, "Patente");
        if (patente == null) {
            return;
        }
        Integer capacidad = pedirEnteroPositivo(scanner, "Capacidad en kilogramos");
        if (capacidad == null) {
            return;
        }
        TipoBasura tipo = pedirTipoBasura(scanner);
        if (tipo == null) {
            return;
        }
        ComunaCamion comuna = pedirComunaCamion(scanner);
        if (comuna == null) {
            return;
        }
        FlotaCamion flota = pedirFlotaCamion(scanner);
        if (flota == null) {
            return;
        }
        CamionRequest solicitud = new CamionRequest(patente, capacidad, tipo, comuna, flota);
        try {
            Camion camion = patenteExistente == null
                    ? camionService.crear(solicitud)
                    : camionService.editar(patenteExistente, solicitud);
            System.out.println("Camión guardado: " + camion.getPatente());
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo guardar el camión: " + exception.getReason());
        }
    }

    private void eliminarCamion(Scanner scanner) {
        System.out.print("Patente del camión a eliminar: ");
        String patente = leerLinea(scanner);
        if (patente == null || patente.isBlank()) {
            return;
        }
        try {
            camionService.eliminar(patente);
            System.out.println("Camión eliminado.");
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo eliminar el camión: " + exception.getReason());
        }
    }

    private void asignarConductor(Scanner scanner) {
        List<Camion> camiones = camionService.listar();
        if (camiones.isEmpty()) {
            System.out.println("No hay camiones registrados.");
            return;
        }
        System.out.println("\n--- Camiones disponibles ---");
        camiones.forEach(camion -> System.out.println(camion.getPatente()));

        List<UsuConductor> conductores = authService.listarConductores();
        if (conductores.isEmpty()) {
            System.out.println("No hay perfiles de conductor registrados.");
            return;
        }
        System.out.println("\n--- Conductores ---");
        conductores.forEach(conductor -> System.out.printf(
                "ID: %d | Usuario: %s | Licencia: %s (vence %s)%n",
                conductor.getId(),
                conductor.getUsuario().getUsername(),
                conductor.getTipoLicencia(),
                conductor.getFechaVencimientoLicencia()));

        String patente = pedirCampoObligatorio(scanner, "Patente del camión");
        if (patente == null) {
            return;
        }
        Long conductorId = pedirId(scanner, "ID del conductor a asignar");
        if (conductorId == null) {
            return;
        }
        try {
            camionService.asignarConductor(patente, conductorId);
            System.out.println("Conductor asignado al camión " + patente + ".");
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo asignar el conductor: " + exception.getReason());
        }
    }

    private ComunaCamion pedirComunaCamion(Scanner scanner) {
        while (true) {
            System.out.println("Comuna: 1. La Florida  2. Puente Alto  3. La Pintana");
            System.out.print("Selecciona la comuna: ");
            String opcion = leerLinea(scanner);
            if (opcion == null) {
                return null;
            }
            switch (opcion) {
                case "1":
                    return ComunaCamion.LA_FLORIDA;
                case "2":
                    return ComunaCamion.PUENTE_ALTO;
                case "3":
                    return ComunaCamion.LA_PINTANA;
                default:
                    System.out.println("Selecciona 1, 2 o 3.");
            }
        }
    }

    private FlotaCamion pedirFlotaCamion(Scanner scanner) {
        while (true) {
            System.out.println("Flota: 1. La Florida  2. Puente Alto  3. La Pintana");
            System.out.print("Selecciona la flota: ");
            String opcion = leerLinea(scanner);
            if (opcion == null) {
                return null;
            }
            switch (opcion) {
                case "1":
                    return FlotaCamion.LA_FLORIDA;
                case "2":
                    return FlotaCamion.PUENTE_ALTO;
                case "3":
                    return FlotaCamion.LA_PINTANA;
                default:
                    System.out.println("Selecciona 1, 2 o 3.");
            }
        }
    }

    private LocalDate pedirVencimientoLicencia(Scanner scanner) {
        while (true) {
            String valor = pedirCampoObligatorio(scanner, "Vencimiento de licencia (AAAA-MM-DD)");
            if (valor == null) {
                return null;
            }
            LocalDate fecha;
            try {
                fecha = LocalDate.parse(valor);
            } catch (DateTimeParseException exception) {
                System.out.println("Ingresa una fecha válida con formato AAAA-MM-DD.");
                continue;
            }
            if (fecha.isBefore(LocalDate.now())) {
                System.out.println("La licencia ya está vencida.");
                continue;
            }
            return fecha;
        }
    }

    private void crearOrden(Scanner scanner, String username) {
        System.out.println("\n--- Crear orden ---");
        String comuna = pedirCampoObligatorio(scanner, "Comuna");
        if (comuna == null) {
            return;
        }
        String calle = pedirCampoObligatorio(scanner, "Calle");
        if (calle == null) {
            return;
        }
        Integer numCalle = pedirNumeroCalle(scanner);
        if (numCalle == null) {
            return;
        }
        TipoBasura tipoBasura = pedirTipoBasura(scanner);
        if (tipoBasura == null) {
            return;
        }

        Orden orden = ordenService.crear(
                username, new OrdenRequest(comuna, calle, numCalle, tipoBasura));
        System.out.println("Orden creada correctamente. ID asignado automáticamente: " + orden.getId());
        imprimirOrden(orden);
    }

    private void listarOrdenes(String username) {
        List<Orden> ordenes = ordenService.listarPropias(username);
        System.out.println("\n--- Mis órdenes ---");
        if (ordenes.isEmpty()) {
            System.out.println("No tienes órdenes registradas.");
            return;
        }
        ordenes.forEach(this::imprimirOrden);
    }

    private void modificarOrden(Scanner scanner, String username) {
        System.out.println("\n--- Modificar orden ---");
        Long id = pedirId(scanner);
        if (id == null) {
            return;
        }
        String comuna = pedirCampoObligatorio(scanner, "Comuna");
        if (comuna == null) {
            return;
        }
        String calle = pedirCampoObligatorio(scanner, "Calle");
        if (calle == null) {
            return;
        }
        Integer numCalle = pedirNumeroCalle(scanner);
        if (numCalle == null) {
            return;
        }
        TipoBasura tipoBasura = pedirTipoBasura(scanner);
        if (tipoBasura == null) {
            return;
        }

        try {
            Orden orden = ordenService.modificar(
                    id, username, new OrdenRequest(comuna, calle, numCalle, tipoBasura));
            System.out.println("Orden modificada.");
            imprimirOrden(orden);
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo modificar la orden: " + exception.getReason());
        }
    }

    private void eliminarOrden(Scanner scanner, String username) {
        System.out.println("\n--- Eliminar orden ---");
        Long id = pedirId(scanner);
        if (id == null) {
            return;
        }
        try {
            ordenService.eliminar(id, username);
            System.out.println("Orden eliminada.");
        } catch (ResponseStatusException exception) {
            System.out.println("No se pudo eliminar la orden: " + exception.getReason());
        }
    }

    private String pedirCampoObligatorio(Scanner scanner, String nombreCampo) {
        while (true) {
            System.out.print(nombreCampo + ": ");
            String valor = leerLinea(scanner);
            if (valor == null) {
                return null;
            }
            if (!valor.isBlank()) {
                return valor;
            }
            System.out.println(nombreCampo + " no puede estar vacío.");
        }
    }

    private Integer pedirNumeroCalle(Scanner scanner) {
        return pedirEnteroPositivo(scanner, "Número de calle");
    }

    private Integer pedirEnteroPositivo(Scanner scanner, String nombreCampo) {
        while (true) {
            System.out.print(nombreCampo + ": ");
            String valor = leerLinea(scanner);
            if (valor == null) {
                return null;
            }
            try {
                int numero = Integer.parseInt(valor);
                if (numero > 0) {
                    return numero;
                }
            } catch (NumberFormatException ignored) {
                // Invalid numeric input is reported and requested again.
            }
            System.out.println("Ingresa un valor entero mayor que cero para " + nombreCampo.toLowerCase() + ".");
        }
    }

    private TipoBasura pedirTipoBasura(Scanner scanner) {
        while (true) {
            System.out.println("Tipo de basura:");
            System.out.println("1. Escombro");
            System.out.println("2. Basura");
            System.out.println("3. Reciclable");
            System.out.print("Selecciona el tipo: ");
            String opcion = leerLinea(scanner);
            if (opcion == null) {
                return null;
            }
            switch (opcion) {
                case "1":
                    return TipoBasura.ESCOMBRO;
                case "2":
                    return TipoBasura.BASURA;
                case "3":
                    return TipoBasura.RECICLABLE;
                default:
                    System.out.println("Tipo no válido. Selecciona 1, 2 o 3.");
            }
        }
    }

    private Long pedirId(Scanner scanner) {
        return pedirId(scanner, "ID de la orden");
    }

    private Long pedirId(Scanner scanner, String nombreCampo) {
        while (true) {
            System.out.print(nombreCampo + ": ");
            String valor = leerLinea(scanner);
            if (valor == null) {
                return null;
            }
            try {
                long id = Long.parseLong(valor);
                if (id > 0) {
                    return id;
                }
            } catch (NumberFormatException ignored) {
                // A non-numeric ID is handled as invalid input and requested again.
            }
            System.out.println("Ingresa un ID numérico mayor que cero.");
        }
    }

    private void imprimirOrden(Orden orden) {
        System.out.println("--------------------------------");
        System.out.println("ID: " + orden.getId());
        System.out.println("Usuario: " + orden.getNombreUsuario());
        System.out.println("Comuna: " + orden.getComuna());
        System.out.println("Calle: " + orden.getCalle());
        System.out.println("Número de calle: " + orden.getNumCalle());
        System.out.println("Tipo: " + textoTipoBasura(orden.getTipoBasura()));
        System.out.println("Estado: " + textoEstado(orden.getEstado()));
        System.out.println("--------------------------------");
    }

    private String textoTipoBasura(TipoBasura tipo) {
        return switch (tipo) {
            case ESCOMBRO -> "Escombro";
            case BASURA -> "Basura";
            case RECICLABLE -> "Reciclable";
        };
    }

    private String textoEstado(EstadoOrden estado) {
        return switch (estado) {
            case EN_PROCESO -> "En proceso";
            case FINALIZADA -> "Finalizada";
            case RECHAZADA -> "Rechazada";
        };
    }

    private String leerLinea(Scanner scanner) {
        return scanner.hasNextLine() ? scanner.nextLine().trim() : null;
    }

    private static String leerClaveOculta(String prompt) {
        Console console = System.console();
        if (console != null) {
            char[] password = console.readPassword("%s", prompt);
            return password == null ? null : new String(password);
        }
        try (Terminal terminal = TerminalBuilder.builder().system(true).build()) {
            return LineReaderBuilder.builder()
                    .terminal(terminal)
                    .build()
                    .readLine(prompt, '\0');
        } catch (IOException exception) {
            throw new IllegalStateException(
                    "No se pudo leer la contraseña de forma segura desde esta terminal", exception);
        }
    }
}
