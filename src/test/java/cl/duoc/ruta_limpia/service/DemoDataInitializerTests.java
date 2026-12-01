package cl.duoc.ruta_limpia.service;

import cl.duoc.ruta_limpia.model.Camion;
import cl.duoc.ruta_limpia.model.ComunaCamion;
import cl.duoc.ruta_limpia.model.Flota;
import cl.duoc.ruta_limpia.model.Usuario;
import cl.duoc.ruta_limpia.model.UsuCliente;
import cl.duoc.ruta_limpia.model.UsuConductor;
import cl.duoc.ruta_limpia.repository.CamionRepository;
import cl.duoc.ruta_limpia.repository.FlotaRepository;
import cl.duoc.ruta_limpia.repository.SolicitudRepository;
import cl.duoc.ruta_limpia.repository.UsuarioRepository;
import cl.duoc.ruta_limpia.repository.UsuClienteRepository;
import cl.duoc.ruta_limpia.repository.UsuConductorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DemoDataInitializerTests {
    @Test
    void createsMissingConsoleTestAccountsWhenDatabaseAlreadyContainsUsers() throws Exception {
        UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
        UsuClienteRepository clienteRepository = mock(UsuClienteRepository.class);
        UsuConductorRepository conductorRepository = mock(UsuConductorRepository.class);
        FlotaRepository flotaRepository = mock(FlotaRepository.class);
        CamionRepository camionRepository = mock(CamionRepository.class);
        SolicitudRepository solicitudRepository = mock(SolicitudRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

        when(usuarioRepository.count()).thenReturn(1L);
        when(usuarioRepository.findByUsernameIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(usuarioRepository.existsByRutIgnoreCase(anyString())).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario usuario = invocation.getArgument(0);
            usuario.setId(1L);
            return usuario;
        });
        when(passwordEncoder.encode(anyString())).thenAnswer(invocation -> "encoded");
        when(flotaRepository.findByComuna(ComunaCamion.LA_FLORIDA)).thenReturn(Optional.empty());
        when(flotaRepository.save(any(Flota.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(clienteRepository.existsByUsuario_Id(1L)).thenReturn(false);
        when(clienteRepository.save(any(UsuCliente.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(conductorRepository.findByUsuarioUsernameIgnoreCase("conductor1")).thenReturn(Optional.empty());
        when(conductorRepository.save(any(UsuConductor.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(camionRepository.findByConductorUsuarioUsernameIgnoreCase("conductor1"))
                .thenReturn(Optional.empty());
        when(camionRepository.existsById("DEMO-01")).thenReturn(false);

        StandardEnvironment environment = new StandardEnvironment();
        environment.setActiveProfiles("login-console");
        ApplicationRunner runner = new DemoDataInitializer().initializeDemoData(
                usuarioRepository,
                clienteRepository,
                conductorRepository,
                flotaRepository,
                camionRepository,
                solicitudRepository,
                passwordEncoder,
                environment);
        runner.run(new DefaultApplicationArguments(new String[0]));

        verify(usuarioRepository).save(org.mockito.ArgumentMatchers.argThat(
                usuario -> "cliente1".equals(usuario.getUsername())
                        && "CLIENTE".equals(usuario.getRol())));
        verify(usuarioRepository).save(org.mockito.ArgumentMatchers.argThat(
                usuario -> "conductor1".equals(usuario.getUsername())
                        && "CONDUCTOR".equals(usuario.getRol())));
        verify(clienteRepository).save(any(UsuCliente.class));
        verify(conductorRepository).save(any(UsuConductor.class));
        var camionCaptor = org.mockito.ArgumentCaptor.forClass(Camion.class);
        verify(camionRepository).save(camionCaptor.capture());
        assertThat(camionCaptor.getValue().getConductor().getUsuario().getUsername())
                .isEqualTo("conductor1");
    }
}
