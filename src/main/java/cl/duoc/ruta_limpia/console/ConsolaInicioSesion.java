package cl.duoc.ruta_limpia.console;

import cl.duoc.ruta_limpia.dto.NuevaSolicitudRequest;
import cl.duoc.ruta_limpia.dto.RegistroRequest;
import cl.duoc.ruta_limpia.model.ComunaCamion;
import cl.duoc.ruta_limpia.model.Solicitud;
import cl.duoc.ruta_limpia.model.TipoBasura;
import cl.duoc.ruta_limpia.model.Usuario;
import cl.duoc.ruta_limpia.service.AuthService;
import cl.duoc.ruta_limpia.service.SolicitudService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.io.Console;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

@Component
@Profile("login-console")
@Order(Ordered.LOWEST_PRECEDENCE)
public class ConsolaInicioSesion implements CommandLineRunner {
    private final AuthService authService;
    private final SolicitudService solicitudService;

    public ConsolaInicioSesion(AuthService authService, SolicitudService solicitudService) {
        this.authService = authService;
        this.solicitudService = solicitudService;
    }

    @Override
    public void run(String... args) {
        Console console = System.console();
        Scanner scanner = console == null ? new Scanner(System.in) : null;

        while (true) {
            System.out.println("\n======================================");
            System.out.println("       SISTEMA DE GESTIÓN");
            System.out.println("======================================");
            System.out.println("1. Iniciar sesión");
            System.out.println("2. Registrarse como usuario");
            System.out.println("0. Salir");
            String opcion = leerLinea("Selecciona una opción: ", console, scanner);
            if (opcion == null || opcion.equals("0")) {
                return;
            }
            if (opcion.equals("2")) {
                registrarUsuario(console, scanner);
                continue;
            }
            if (!opcion.equals("1")) {
                System.out.println("Opción no válida.");
                continue;
            }

            Optional<Usuario> usuario = iniciarSesion(console, scanner);
            if (usuario.isEmpty()) {
                if (console == null && !scanner.hasNextLine()) {
                    return;
                }
                continue;
            }

            if (!menuUsuario(usuario.get(), console, scanner)) {
                return;
            }
        }
    }

    private void registrarUsuario(Console console, Scanner scanner) {
        System.out.println("\n--- REGISTRO DE USUARIO ---");
        String username = leerCampoObligatorio("Nombre de usuario: ", 80, console, scanner);
        if (username == null) {
            return;
        }
        String password = leerContrasenaRegistro(console, scanner);
        if (password == null) {
            return;
        }
        String rut = leerCampoObligatorio("RUT: ", 20, console, scanner);
        if (rut == null) {
            return;
        }
        String nombre = leerCampoObligatorio("Nombre: ", 80, console, scanner);
        if (nombre == null) {
            return;
        }
        String apellido = leerCampoObligatorio("Apellido: ", 80, console, scanner);
        if (apellido == null) {
            return;
        }
        Integer edad = leerEnteroEnRango("Edad (18-120): ", 18, 120, console, scanner);
        if (edad == null) {
            return;
        }
        ComunaCamion comuna = leerComuna(console, scanner);
        if (comuna == null) {
            return;
        }
        String calle = leerCampoObligatorio("Calle: ", 120, console, scanner);
        if (calle == null) {
            return;
        }
        Integer numCalle = leerEnteroEnRango("Número de calle: ", 1, Integer.MAX_VALUE, console, scanner);
        if (numCalle == null) {
            return;
        }

        try {
            Usuario usuario = authService.registrar(new RegistroRequest(
                    username, password, rut, nombre, apellido, edad, comuna, calle, numCalle));
            System.out.printf(
                    "Registro completado para %s. Ya puedes iniciar sesión.%n",
                    usuario.getUsername());
        } catch (ResponseStatusException exception) {
            System.out.printf("No se pudo completar el registro: %s%n", exception.getReason());
        }
    }

    private String leerCampoObligatorio(String mensaje, int longitudMaxima, Console console, Scanner scanner) {
        while (true) {
            String valor = leerLinea(mensaje, console, scanner);
            if (valor == null) {
                return null;
            }
            if (valor.isBlank()) {
                System.out.println("Este campo es obligatorio.");
                continue;
            }
            if (valor.length() > longitudMaxima) {
                System.out.printf("El máximo permitido es de %d caracteres.%n", longitudMaxima);
                continue;
            }
            return valor;
        }
    }

    private String leerContrasenaRegistro(Console console, Scanner scanner) {
        while (true) {
            String password = leerContrasena(console, scanner);
            if (password == null) {
                return null;
            }
            if (password.length() >= 4
                    && password.getBytes(StandardCharsets.UTF_8).length <= 72) {
                return password;
            }
            System.out.println("La contraseña debe tener al menos 4 caracteres y máximo 72 bytes UTF-8.");
        }
    }

    private Integer leerEnteroEnRango(
            String mensaje, int minimo, int maximo, Console console, Scanner scanner) {
        while (true) {
            String entrada = leerLinea(mensaje, console, scanner);
            if (entrada == null) {
                return null;
            }
            try {
                int valor = Integer.parseInt(entrada);
                if (valor >= minimo && valor <= maximo) {
                    return valor;
                }
            } catch (NumberFormatException exception) {
                System.out.println("Ingresa un número entero válido.");
                continue;
            }
            System.out.printf("El valor debe estar entre %d y %d.%n", minimo, maximo);
        }
    }

    private ComunaCamion leerComuna(Console console, Scanner scanner) {
        ComunaCamion[] comunas = ComunaCamion.values();
        System.out.println("Comuna:");
        for (int index = 0; index < comunas.length; index++) {
            System.out.printf("%d. %s%n", index + 1, comunas[index]);
        }
        Integer opcion = leerEnteroEnRango("Selecciona una comuna: ", 1, comunas.length, console, scanner);
        return opcion == null ? null : comunas[opcion - 1];
    }

    private boolean menuUsuario(Usuario usuario, Console console, Scanner scanner) {
        boolean esCliente = "CLIENTE".equalsIgnoreCase(usuario.getRol())
                || "USER".equalsIgnoreCase(usuario.getRol());
        System.out.printf(
                "%nSesión iniciada: %s (rol: %s).%n",
                usuario.getUsername(),
                usuario.getRol());

        if ("CONDUCTOR".equalsIgnoreCase(usuario.getRol())) {
            return menuConductor(usuario.getUsername(), console, scanner);
        }

        while (true) {
            System.out.println("\n======================================");
            System.out.println("             MENÚ DE USUARIO");
            System.out.println("======================================");
            if (esCliente) {
                System.out.println("1. Ver mis solicitudes");
                System.out.println("2. Crear una solicitud");
                System.out.println("3. Editar una solicitud pendiente");
                System.out.println("4. Eliminar una solicitud pendiente");
                System.out.println("5. Cerrar sesión");
            } else {
                System.out.println("1. Cerrar sesión");
            }
            System.out.println("0. Salir");
            String opcion = leerLinea("Selecciona una opción: ", console, scanner);
            if (opcion == null || opcion.equals("0")) {
                return false;
            }

            if (esCliente && opcion.equals("1")) {
                mostrarSolicitudes(usuario.getUsername(), console, scanner);
            } else if (esCliente && opcion.equals("2")) {
                crearSolicitud(usuario.getUsername(), console, scanner);
            } else if (esCliente && opcion.equals("3")) {
                editarSolicitud(usuario.getUsername(), console, scanner);
            } else if (esCliente && opcion.equals("4")) {
                eliminarSolicitud(usuario.getUsername(), console, scanner);
            } else if ((esCliente && opcion.equals("5")) || (!esCliente && opcion.equals("1"))) {
                System.out.println("Sesión cerrada.");
                return true;
            } else {
                System.out.println("Opción no válida.");
            }
        }
    }

    private boolean menuConductor(String username, Console console, Scanner scanner) {
        while (true) {
            System.out.println("\n======================================");
            System.out.println("              MENÚ CONDUCTOR");
            System.out.println("======================================");
            System.out.println("1. Ver solicitudes disponibles de mi flota");
            System.out.println("2. Aceptar una solicitud");
            System.out.println("3. Rechazar una solicitud");
            System.out.println("4. Ver solicitudes asignadas a mi camión");
            System.out.println("5. Finalizar una solicitud");
            System.out.println("6. Cerrar sesión");
            System.out.println("0. Salir");
            String opcion = leerLinea("Selecciona una opción: ", console, scanner);
            if (opcion == null || opcion.equals("0")) {
                return false;
            }

            switch (opcion) {
                case "1" -> mostrarSolicitudesConductor(
                        solicitudService.listarDisponibles(username),
                        "No hay solicitudes disponibles para tu flota.", console, scanner);
                case "2" -> {
                    cambiarEstadoSolicitud(username, console, scanner, true);
                    esperarEnter(console, scanner);
                }
                case "3" -> {
                    cambiarEstadoSolicitud(username, console, scanner, false);
                    esperarEnter(console, scanner);
                }
                case "4" -> mostrarSolicitudesConductor(
                        solicitudService.listarAsignadas(username),
                        "Aún no tienes solicitudes asignadas.", console, scanner);
                case "5" -> {
                    finalizarSolicitud(username, console, scanner);
                    esperarEnter(console, scanner);
                }
                case "6" -> {
                    System.out.println("Sesión cerrada.");
                    return true;
                }
                default -> System.out.println("Opción no válida.");
            }
        }
    }

    private void mostrarSolicitudesConductor(
            List<Solicitud> solicitudes,
            String mensajeVacio,
            Console console,
            Scanner scanner) {
        if (solicitudes.isEmpty()) {
            System.out.println(mensajeVacio);
            esperarEnter(console, scanner);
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
        esperarEnter(console, scanner);
    }

    private void cambiarEstadoSolicitud(
            String username,
            Console console,
            Scanner scanner,
            boolean aceptar) {
        String accion = aceptar ? "aceptar" : "rechazar";
        Long id = leerIdSolicitud("Número de solicitud que deseas " + accion + ": ", console, scanner);
        if (id == null) {
            return;
        }
        try {
            Solicitud solicitud = aceptar
                    ? solicitudService.aceptar(id, username)
                    : solicitudService.rechazar(id, username);
            if (aceptar) {
                System.out.printf("Solicitud #%d aceptada y asignada a tu camión.%n", solicitud.getId());
            } else {
                System.out.printf(
                        "Solicitud #%d rechazada. Seguirá pendiente para otros conductores de la flota.%n",
                        solicitud.getId());
            }
        } catch (ResponseStatusException exception) {
            System.out.printf("No se pudo %s la solicitud: %s%n", accion, exception.getReason());
        }
    }

    private void finalizarSolicitud(String username, Console console, Scanner scanner) {
        Long id = leerIdSolicitud("Número de solicitud que deseas finalizar: ", console, scanner);
        if (id == null) {
            return;
        }
        try {
            Solicitud solicitud = solicitudService.completar(id, username);
            System.out.printf("Solicitud #%d finalizada correctamente.%n", solicitud.getId());
        } catch (ResponseStatusException exception) {
            System.out.printf("No se pudo finalizar la solicitud: %s%n", exception.getReason());
        }
    }

    private Long leerIdSolicitud(String mensaje, Console console, Scanner scanner) {
        while (true) {
            String entrada = leerLinea(mensaje, console, scanner);
            if (entrada == null) {
                return null;
            }
            try {
                long id = Long.parseLong(entrada);
                if (id > 0) {
                    return id;
                }
            } catch (NumberFormatException exception) {
                System.out.println("Ingresa un número de solicitud válido.");
                continue;
            }
            System.out.println("El número de solicitud debe ser mayor que cero.");
        }
    }

    private void mostrarSolicitudes(String username, Console console, Scanner scanner) {
        List<Solicitud> solicitudes = solicitudService.listarPropias(username);
        if (solicitudes.isEmpty()) {
            System.out.println("\nAún no tienes solicitudes creadas.");
            esperarEnter(console, scanner);
            return;
        }

        DateTimeFormatter formatoFecha = DateTimeFormatter
                .ofPattern("dd-MM-yyyy HH:mm")
                .withZone(ZoneId.systemDefault());
        System.out.println("\nTus solicitudes:");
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
        esperarEnter(console, scanner);
    }

    private void editarSolicitud(String username, Console console, Scanner scanner) {
        Long id = leerIdSolicitud("Número de solicitud que deseas editar: ", console, scanner);
        if (id == null) {
            return;
        }
        TipoBasura[] tipos = TipoBasura.values();
        for (int index = 0; index < tipos.length; index++) {
            System.out.printf("%d. %s%n", index + 1, tipos[index]);
        }
        TipoBasura tipoBasura = leerTipoBasura(tipos, console, scanner);
        if (tipoBasura == null) {
            return;
        }
        Integer pesoKg = leerPeso(console, scanner);
        if (pesoKg == null) {
            return;
        }
        try {
            solicitudService.modificar(id, username, new NuevaSolicitudRequest(tipoBasura, pesoKg));
            System.out.printf("Solicitud #%d actualizada correctamente.%n", id);
        } catch (ResponseStatusException exception) {
            System.out.printf("No se pudo editar la solicitud: %s%n", exception.getReason());
        }
    }

    private void eliminarSolicitud(String username, Console console, Scanner scanner) {
        Long id = leerIdSolicitud("Número de solicitud que deseas eliminar: ", console, scanner);
        if (id == null) {
            return;
        }
        String confirmacion = leerLinea("¿Confirmas la eliminación? (s/n): ", console, scanner);
        if (confirmacion == null || !confirmacion.equalsIgnoreCase("s")) {
            System.out.println("Eliminación cancelada.");
            return;
        }
        try {
            solicitudService.eliminar(id, username);
            System.out.printf("Solicitud #%d eliminada correctamente.%n", id);
        } catch (ResponseStatusException exception) {
            System.out.printf("No se pudo eliminar la solicitud: %s%n", exception.getReason());
        }
    }

    private void crearSolicitud(String username, Console console, Scanner scanner) {
        System.out.println("\n--- FORMULARIO DE NUEVA SOLICITUD ---");
        TipoBasura[] tipos = TipoBasura.values();
        for (int index = 0; index < tipos.length; index++) {
            System.out.printf("%d. %s%n", index + 1, tipos[index]);
        }

        TipoBasura tipoBasura = leerTipoBasura(tipos, console, scanner);
        if (tipoBasura == null) {
            return;
        }
        Integer pesoKg = leerPeso(console, scanner);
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
            System.out.printf("No se pudo crear la solicitud: %s%n", exception.getReason());
        }
    }

    private TipoBasura leerTipoBasura(TipoBasura[] tipos, Console console, Scanner scanner) {
        while (true) {
            String entrada = leerLinea("Tipo de residuo: ", console, scanner);
            if (entrada == null) {
                return null;
            }
            try {
                int opcion = Integer.parseInt(entrada);
                if (opcion >= 1 && opcion <= tipos.length) {
                    return tipos[opcion - 1];
                }
            } catch (NumberFormatException exception) {
                System.out.println("Ingresa el número de una opción válida.");
                continue;
            }
            System.out.println("Opción no válida.");
        }
    }

    private Integer leerPeso(Console console, Scanner scanner) {
        while (true) {
            String entrada = leerLinea("Peso estimado en kilogramos: ", console, scanner);
            if (entrada == null) {
                return null;
            }
            try {
                int pesoKg = Integer.parseInt(entrada);
                if (pesoKg > 0) {
                    return pesoKg;
                }
            } catch (NumberFormatException exception) {
                System.out.println("Ingresa un peso en kilogramos usando números enteros.");
                continue;
            }
            System.out.println("El peso debe ser mayor que cero.");
        }
    }

    private Optional<Usuario> iniciarSesion(Console console, Scanner scanner) {
        while (true) {
            String username = leerLinea("Usuario: ", console, scanner);
            if (username == null) {
                return Optional.empty();
            }
            String password = leerContrasena(console, scanner);
            if (password == null) {
                return Optional.empty();
            }

            Optional<Usuario> usuario = authService.autenticar(username, password);
            if (usuario.isPresent()) {
                return usuario;
            }
            System.out.println("Usuario o contraseña incorrectos. Intenta nuevamente.");
        }
    }

    private String leerLinea(String mensaje, Console console, Scanner scanner) {
        if (console != null) {
            return console.readLine(mensaje);
        }
        System.out.print(mensaje);
        return scanner.hasNextLine() ? scanner.nextLine().trim() : null;
    }

    private String leerContrasena(Console console, Scanner scanner) {
        if (console != null) {
            char[] password = console.readPassword("Contraseña: ");
            return password == null ? null : new String(password);
        }
        return leerLinea("Contraseña: ", null, scanner);
    }

    private void esperarEnter(Console console, Scanner scanner) {
        leerLinea("\nPresiona Enter para volver al menú...", console, scanner);
    }
}
