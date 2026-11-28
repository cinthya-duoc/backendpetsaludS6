package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.jwt.JwtAuthFilter;
import com.petsalud.backendpetsalud.jwt.JwtRevocations;
import com.petsalud.backendpetsalud.jwt.JwtUtil;
import com.petsalud.backendpetsalud.security.*;
import com.petsalud.backendpetsalud.security.monitor.ActividadSospechosaService;
import com.petsalud.backendpetsalud.service.ExpedienteMedicoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import com.petsalud.backendpetsalud.entity.ExpedienteMedico;
import io.jsonwebtoken.JwtException;
import java.util.Optional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;


import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({
        ExpedienteMedicoController.class,
        VentaController.class
})
@Import({
        SecurityConfig.class,
        JwtAuthFilter.class,
        JwtAuthenticationEntryPoint.class,
        JwtAccessDeniedHandler.class
})
class ExpedienteMedicoHttpTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ExpedienteMedicoService expedienteMedicoService;

    // Conservamos el filtro real y simulamos sus dependencias externas.
    @MockBean
    private JwtUtil jwtUtil;

    @MockBean
    private JwtRevocations revocations;

    @MockBean
    private UsuarioDetailsService usuarioDetailsService;

    @MockBean
    private ActividadSospechosaService actividadSospechosaService;

    @MockBean(name = "propiedad")
    private Propiedad propiedad;

    @MockBean
    private com.petsalud.backendpetsalud.service.VentaService ventaService;

    @Test
    void solicitudSinTokenRecibeUnauthorized() throws Exception {
        mockMvc.perform(get("/api/expedientes/10"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/json"))
                .andExpect(jsonPath("$.status").value(401));

        // Una solicitud no autenticada no debe consultar datos clínicos.
        verifyNoInteractions(expedienteMedicoService);
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void clienteRecibeForbiddenAlConsultarExpedientePorId()
            throws Exception {

        mockMvc.perform(get("/api/expedientes/10"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/json"))
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(expedienteMedicoService);
    }

    @Test
    void tokenRechazadoPorElValidadorRecibeUnauthorized() throws Exception {
        // Simulamos el rechazo del validador y ejercitamos el filtro JWT real.
        when(jwtUtil.validate("token-invalido"))
                .thenThrow(new JwtException("Token inválido"));

        mockMvc.perform(get("/api/expedientes/10")
                        .header("Authorization", "Bearer token-invalido"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/json"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message")
                        .value("Token inválido o expirado"));

        verify(jwtUtil).validate("token-invalido");
        verifyNoInteractions(expedienteMedicoService);
    }

    @Test
    @WithMockUser(authorities = "VETERINARIO")
    void empleadoPuedeConsultarUnExpedientePorHttp() throws Exception {
        ExpedienteMedico registro = new ExpedienteMedico();
        registro.setId(10L);
        registro.setDescripcion("Control general");
        registro.setDiagnostico("Paciente saludable");
        registro.setTratamiento("Mantener controles preventivos");

        when(expedienteMedicoService.obtenerRegistroPorId(10L))
                .thenReturn(Optional.of(registro));

        mockMvc.perform(get("/api/expedientes/10"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/json"))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.diagnostico")
                        .value("Paciente saludable"));

        verify(expedienteMedicoService).obtenerRegistroPorId(10L);
    }

    @Test
    void tokenRevocadoRecibeUnauthorized() throws Exception {
        String jti = "11111111-1111-4111-8111-111111111111";

        var claims = io.jsonwebtoken.Jwts.claims()
                .id(jti)
                .subject("empleado@example.test")
                .build();

        // El token supera la validación, pero su identificador está revocado.
        when(jwtUtil.validate("token-revocado")).thenReturn(claims);
        when(revocations.isRevoked(jti)).thenReturn(true);

        mockMvc.perform(get("/api/expedientes/10")
                        .header("Authorization", "Bearer token-revocado"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(
                        "application/json"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.message")
                        .value("Token inválido o expirado"));

        verify(jwtUtil).validate("token-revocado");
        verify(revocations).isRevoked(jti);

        // Un token revocado no debe cargar la cuenta ni consultar expedientes.
        verifyNoInteractions(
                usuarioDetailsService,
                expedienteMedicoService
        );
    }

    @Test
    void tokenAceptadoAutenticaAlEmpleadoYPermiteConsultar() throws Exception {
        String jti = "22222222-2222-4222-8222-222222222222";

        var claims = io.jsonwebtoken.Jwts.claims()
                .id(jti)
                .subject("empleado@example.test")
                .build();

        var empleado = org.springframework.security.core.userdetails.User
                .withUsername("empleado@example.test")
                .password("hash-de-prueba")
                .authorities("VETERINARIO")
                .build();

        ExpedienteMedico registro = new ExpedienteMedico();
        registro.setId(10L);
        registro.setDescripcion("Control general");
        registro.setDiagnostico("Paciente saludable");
        registro.setTratamiento("Mantener controles preventivos");

        when(jwtUtil.validate("token-aceptado")).thenReturn(claims);
        when(revocations.isRevoked(jti)).thenReturn(false);
        when(usuarioDetailsService.loadUserByUsername("empleado@example.test"))
                .thenReturn(empleado);
        when(jwtUtil.matchesCurrentCredentials(claims, empleado))
                .thenReturn(true);
        when(expedienteMedicoService.obtenerRegistroPorId(10L))
                .thenReturn(Optional.of(registro));

        // Sin @WithMockUser: la identidad debe establecerla el filtro JWT.
        mockMvc.perform(get("/api/expedientes/10")
                        .header("Authorization", "Bearer token-aceptado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.diagnostico")
                        .value("Paciente saludable"));

        verify(jwtUtil).validate("token-aceptado");
        verify(revocations).isRevoked(jti);
        verify(usuarioDetailsService)
                .loadUserByUsername("empleado@example.test");
        verify(jwtUtil).matchesCurrentCredentials(claims, empleado);
        verify(expedienteMedicoService).obtenerRegistroPorId(10L);
    }

    @Test
    @WithMockUser(authorities = "VETERINARIO")
    void registroSinDiagnosticoRecibeBadRequest() throws Exception {
        // El cuerpo omite un campo obligatorio.
        String cuerpo = """
            {
                "descripcion": "Control general",
                "tratamiento": "Mantener controles preventivos"
            }
            """;

        mockMvc.perform(post("/api/expedientes")
                        .param("mascotaId", "2")
                        .param("veterinarioId", "4")
                        .contentType("application/json")
                        .content(cuerpo))
                .andExpect(status().isBadRequest());

        // @Valid debe rechazar el cuerpo antes de invocar el servicio.
        verifyNoInteractions(expedienteMedicoService);
    }

    @Test
    @WithMockUser(authorities = "VETERINARIO")
    void registroCompletoLlegaAlServicioYRecibeOk() throws Exception {
        String cuerpo = """
            {
                "descripcion": "Control general",
                "diagnostico": "Paciente saludable",
                "tratamiento": "Mantener controles preventivos"
            }
            """;

        when(expedienteMedicoService.agregarRegistro(
                org.mockito.ArgumentMatchers.eq(2L),
                org.mockito.ArgumentMatchers.eq(4L),
                org.mockito.ArgumentMatchers.any(ExpedienteMedico.class)
        )).thenAnswer(invocacion -> {
            ExpedienteMedico registro = invocacion.getArgument(2);
            registro.setId(10L);
            return registro;
        });

        mockMvc.perform(post("/api/expedientes")
                        .param("mascotaId", "2")
                        .param("veterinarioId", "4")
                        .contentType("application/json")
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.diagnostico")
                        .value("Paciente saludable"));

        // Inspeccionamos lo que realmente recibió el servicio desde el JSON.
        var captor = org.mockito.ArgumentCaptor
                .forClass(ExpedienteMedico.class);

        verify(expedienteMedicoService).agregarRegistro(
                org.mockito.ArgumentMatchers.eq(2L),
                org.mockito.ArgumentMatchers.eq(4L),
                captor.capture()
        );

        org.junit.jupiter.api.Assertions.assertAll(
                () -> org.junit.jupiter.api.Assertions.assertEquals(
                        "Control general", captor.getValue().getDescripcion()),
                () -> org.junit.jupiter.api.Assertions.assertEquals(
                        "Paciente saludable", captor.getValue().getDiagnostico()),
                () -> org.junit.jupiter.api.Assertions.assertEquals(
                        "Mantener controles preventivos",
                        captor.getValue().getTratamiento())
        );
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void clienteNoPuedeListarTodasLasVentasPorHttp() throws Exception {
        mockMvc.perform(get("/api/ventas"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(ventaService);
    }

    @Test
    @WithMockUser(authorities = "VETERINARIO")
    void empleadoNoPuedeListarTodasLasVentasPorHttp() throws Exception {
        mockMvc.perform(get("/api/ventas"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(ventaService);
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void gerentePuedeListarTodasLasVentasPorHttp() throws Exception {
        when(ventaService.listarTodasLasVentas())
                .thenReturn(java.util.List.of());

        mockMvc.perform(get("/api/ventas"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));

        verify(ventaService).listarTodasLasVentas();
    }

}