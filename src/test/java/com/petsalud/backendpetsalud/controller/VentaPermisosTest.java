package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.security.Propiedad;
import com.petsalud.backendpetsalud.service.VentaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import com.petsalud.backendpetsalud.entity.Venta;
import org.springframework.http.HttpStatus;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Ejecuta las reglas de @PreAuthorize del controlador con roles simulados.
 * El servicio de ventas y la consulta de propiedad se reemplazan por mocks.
 */
@SpringJUnitConfig(VentaPermisosTest.Config.class)
class VentaPermisosTest {

    // Carga la seguridad por método y el controlador sin iniciar la aplicación completa.
    @Configuration
    @EnableMethodSecurity
    @Import(VentaController.class)
    static class Config {
    }

    @Autowired
    private VentaController controlador;

    @MockBean
    private VentaService ventaService;

    @MockBean(name = "propiedad")
    private Propiedad propiedad;

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void clientePuedeComprarConSuPropioId() {
        var autenticacion = SecurityContextHolder.getContext().getAuthentication();
        when(propiedad.esUsuario(3L, autenticacion)).thenReturn(true);

        controlador.realizarVenta(3L, List.of(1L));

        verify(ventaService).realizarVenta(3L, List.of(1L));
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void clienteNoPuedeComprarConUnIdAjeno() {
        var autenticacion = SecurityContextHolder.getContext().getAuthentication();
        when(propiedad.esUsuario(4L, autenticacion)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> controlador.realizarVenta(4L, List.of(1L)));

        verifyNoInteractions(ventaService);
    }

    @Test
    @WithMockUser(authorities = "VETERINARIO")
    void empleadoPuedeRegistrarUnaVentaParaOtroUsuario() {
        controlador.realizarVenta(4L, List.of(1L));

        verify(ventaService).realizarVenta(4L, List.of(1L));
    }

    @Test
    @WithMockUser(authorities = "ADMIN")
    void gerentePuedeRegistrarUnaVentaParaOtroUsuario() {
        controlador.realizarVenta(4L, List.of(1L));

        verify(ventaService).realizarVenta(4L, List.of(1L));
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void clientePuedeConsultarUnaVentaPropia() {
        var autenticacion =
                SecurityContextHolder.getContext().getAuthentication();

        Venta venta = Venta.builder().id(10L).build();

        when(propiedad.esDuenoDeVenta(10L, autenticacion))
                .thenReturn(true);
        when(ventaService.obtenerVentaPorId(10L))
                .thenReturn(Optional.of(venta));

        var respuesta = controlador.obtenerVentaPorId(10L);

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        assertSame(venta, respuesta.getBody());

        verify(propiedad).esDuenoDeVenta(10L, autenticacion);
        verify(ventaService).obtenerVentaPorId(10L);
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void clienteNoPuedeConsultarUnaVentaAjena() {
        var autenticacion =
                SecurityContextHolder.getContext().getAuthentication();

        when(propiedad.esDuenoDeVenta(10L, autenticacion))
                .thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> controlador.obtenerVentaPorId(10L)
        );

        // La venta ajena no debe consultarse después del rechazo.
        verifyNoInteractions(ventaService);
        verify(propiedad).esDuenoDeVenta(10L, autenticacion);
    }

    @Test
    @WithMockUser(authorities = "VETERINARIO")
    void empleadoRecibeNotFoundCuandoLaVentaNoExiste() {
        when(ventaService.obtenerVentaPorId(99L))
                .thenReturn(Optional.empty());

        var respuesta = controlador.obtenerVentaPorId(99L);

        assertEquals(HttpStatus.NOT_FOUND, respuesta.getStatusCode());
        org.junit.jupiter.api.Assertions.assertNull(respuesta.getBody());

        verify(ventaService).obtenerVentaPorId(99L);
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void clientePuedeListarSusVentas() {
        var autenticacion =
                SecurityContextHolder.getContext().getAuthentication();

        List<Venta> ventas = List.of(
                Venta.builder().id(10L).build()
        );

        when(propiedad.esUsuario(3L, autenticacion)).thenReturn(true);
        when(ventaService.listarVentasPorUsuario(3L)).thenReturn(ventas);

        var respuesta = controlador.listarVentasPorUsuario(3L);

        assertEquals(HttpStatus.OK, respuesta.getStatusCode());
        assertSame(ventas, respuesta.getBody());

        verify(propiedad).esUsuario(3L, autenticacion);
        verify(ventaService).listarVentasPorUsuario(3L);
    }

    @Test
    @WithMockUser(authorities = "CLIENTE")
    void clienteNoPuedeListarLasVentasDeOtraPersona() {
        var autenticacion =
                SecurityContextHolder.getContext().getAuthentication();

        when(propiedad.esUsuario(5L, autenticacion)).thenReturn(false);

        assertThrows(
                AccessDeniedException.class,
                () -> controlador.listarVentasPorUsuario(5L)
        );

        // La autorización debe impedir la consulta de compras ajenas.
        verifyNoInteractions(ventaService);
        verify(propiedad).esUsuario(5L, autenticacion);
    }

}