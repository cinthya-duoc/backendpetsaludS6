package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Prueba las reglas de venta con repositorios simulados, incluidos los rechazos,
 * el total, el descuento de stock y las asociaciones del objeto que se guarda.
 */
@ExtendWith(MockitoExtension.class)
class VentaServiceImplTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private ProductoRepository productoRepository;

    @Mock
    private VentaRepository ventaRepository;

    @InjectMocks
    private VentaServiceImpl ventaService;

    @Test
    void rechazaLaVentaCuandoElProductoNoTieneStock() {
        Usuario usuario = usuarioValido();
        Producto alimento = producto(1L, "Alimento", 0, "1200.00");

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuario));
        when(productoRepository.findAllById(List.of(1L))).thenReturn(List.of(alimento));

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> ventaService.realizarVenta(3L, List.of(1L))
        );

        assertTrue(error.getMessage().contains("no tiene stock disponible"));
        verifyNoInteractions(ventaRepository);
    }

    @Test
    void rechazaLaVentaCuandoElProductoNoExiste() {
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioValido()));
        when(productoRepository.findAllById(List.of(99L))).thenReturn(List.of());

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> ventaService.realizarVenta(3L, List.of(99L))
        );

        assertTrue(error.getMessage().contains("productos no fueron encontrados"));
        verifyNoInteractions(ventaRepository);
    }

    @Test
    void rechazaLaVentaCuandoElUsuarioNoExiste() {
        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> ventaService.realizarVenta(99L, List.of(1L))
        );

        assertTrue(error.getMessage().contains("Usuario no encontrado"));
        verifyNoInteractions(productoRepository, ventaRepository);
    }

    @Test
    void calculaElTotalSumandoLosPreciosDeLosProductos() {
        Producto alimento = producto(1L, "Alimento", 2, "1200.00");
        Producto juguete = producto(2L, "Juguete", 3, "2500.00");

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioValido()));
        when(productoRepository.findAllById(List.of(1L, 2L)))
                .thenReturn(List.of(alimento, juguete));
        when(ventaRepository.save(any(Venta.class)))
                .thenAnswer(llamada -> llamada.getArgument(0));

        Venta venta = ventaService.realizarVenta(3L, List.of(1L, 2L));

        assertEquals(new BigDecimal("3700.00"), venta.getTotal());
    }

    @Test
    void descuentaUnaUnidadDeStockPorCadaProductoVendido() {
        Producto alimento = producto(1L, "Alimento", 2, "1200.00");
        Producto juguete = producto(2L, "Juguete", 3, "2500.00");

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioValido()));
        when(productoRepository.findAllById(List.of(1L, 2L)))
                .thenReturn(List.of(alimento, juguete));

        ventaService.realizarVenta(3L, List.of(1L, 2L));

        assertEquals(1, alimento.getStock());
        assertEquals(2, juguete.getStock());
        verify(productoRepository).save(alimento);
        verify(productoRepository).save(juguete);
    }

    @Test
    void vinculaLaVentaConElUsuarioCorrecto() {
        Producto alimento = producto(1L, "Alimento", 2, "1200.00");

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioValido()));
        when(productoRepository.findAllById(List.of(1L))).thenReturn(List.of(alimento));

        ventaService.realizarVenta(3L, List.of(1L));

        ArgumentCaptor<Venta> captor = ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository).save(captor.capture());

        assertEquals(3L, captor.getValue().getUsuario().getId());
    }

    @Test
    void vinculaLaVentaConLosProductosSolicitados() {
        Producto alimento = producto(1L, "Alimento", 2, "1200.00");
        Producto juguete = producto(2L, "Juguete", 3, "2500.00");

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioValido()));
        when(productoRepository.findAllById(List.of(1L, 2L)))
                .thenReturn(List.of(juguete, alimento));

        ventaService.realizarVenta(3L, List.of(1L, 2L));

        ArgumentCaptor<Venta> captor = ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository).save(captor.capture());

        // La relación depende de los productos asociados, independientemente del orden del repositorio.
        List<Long> idsAsociados = captor.getValue().getProductos().stream()
                .map(Producto::getId)
                .sorted()
                .toList();

        assertEquals(List.of(1L, 2L), idsAsociados);
    }

    @Test
    void rechazaLaVentaCuandoElUsuarioNoTieneDireccion() {
        Usuario usuarioSinDireccion = Usuario.builder()
                .id(3L)
                .nombre("Ana")
                .apellido("Perez")
                .email("cliente@example.test")
                .build();

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioSinDireccion));

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> ventaService.realizarVenta(3L, List.of(1L))
        );

        assertTrue(error.getMessage().contains("datos incompletos"));
        verifyNoInteractions(productoRepository, ventaRepository);
    }

    // Las pruebas de productos y stock usan una ficha completa para llegar a esas reglas.
    private Usuario usuarioValido() {
        return Usuario.builder()
                .id(3L)
                .nombre("Ana")
                .apellido("Perez")
                .email("cliente@example.test")
                .direccion("Avenida de prueba 123")
                .build();
    }

    private Producto producto(Long id, String nombre, int stock, String precio) {
        return Producto.builder()
                .id(id)
                .nombre(nombre)
                .stock(stock)
                .precio(new BigDecimal(precio))
                .build();
    }
    @ParameterizedTest(name = "Ficha sin {0} se rechaza en el servicio")
    @ValueSource(strings = {"nombre", "apellido", "email", "direccion"})
    void validaFichaPersistidaAntesDeConsultarProductos(String campo) {
        Usuario usuario = usuarioValido();
        switch (campo) {
            case "nombre" -> usuario.setNombre(null);
            case "apellido" -> usuario.setApellido(null);
            case "email" -> usuario.setEmail(null);
            case "direccion" -> usuario.setDireccion(null);
            default -> throw new IllegalArgumentException("Campo desconocido");
        }
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuario));

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ventaService.realizarVenta(3L, List.of(1L)));

        assertEquals("El usuario tiene datos incompletos", error.getMessage());
        verifyNoInteractions(productoRepository, ventaRepository);
    }

    @Test
    void calculaVentaDeUnSoloProducto() {
        Producto articulo = producto(1L, "Alimento", 2, "12.345");
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioValido()));
        when(productoRepository.findAllById(List.of(1L))).thenReturn(List.of(articulo));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(llamada -> llamada.getArgument(0));

        Venta venta = ventaService.realizarVenta(3L, List.of(1L));

        assertEquals(new BigDecimal("12.345"), venta.getTotal());
        assertEquals(1, articulo.getStock());
    }

    @ParameterizedTest(name = "Suma {0} + {1} = {2}")
    @CsvSource({"12.3, 0.45, 12.75", "0.10, 0.20, 0.30", "12.345, 0.005, 12.350"})
    void sumaPreciosConDistintasEscalas(String primerPrecio, String segundoPrecio, String esperado) {
        Producto primero = producto(1L, "Alimento", 2, primerPrecio);
        Producto segundo = producto(2L, "Juguete", 2, segundoPrecio);
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuarioValido()));
        when(productoRepository.findAllById(List.of(1L, 2L))).thenReturn(List.of(primero, segundo));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(llamada -> llamada.getArgument(0));

        Venta venta = ventaService.realizarVenta(3L, List.of(1L, 2L));

        assertEquals(new BigDecimal(esperado), venta.getTotal());
    }

    @Test
    void rechazaListaVaciaAntesDeConsultarRepositorios() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ventaService.realizarVenta(3L, List.of()));

        assertEquals("La venta requiere al menos un producto", error.getMessage());
        verifyNoInteractions(usuarioRepository, productoRepository, ventaRepository);
    }

    @Test
    void rechazaListaNulaAntesDeConsultarRepositorios() {
        assertThrows(IllegalArgumentException.class,
                () -> ventaService.realizarVenta(3L, null));

        verifyNoInteractions(usuarioRepository, productoRepository, ventaRepository);
    }

    @Test
    void noDescuentaStockSiOtroProductoDeLaVentaEstaAgotado() {
        Producto disponible = producto(1L, "Alimento", 2, "1200.00");
        Producto agotado = producto(2L, "Juguete", 0, "2500.00");

        when(usuarioRepository.findById(3L))
                .thenReturn(Optional.of(usuarioValido()));
        when(productoRepository.findAllById(List.of(1L, 2L)))
                .thenReturn(List.of(disponible, agotado));

        assertThrows(
                IllegalArgumentException.class,
                () -> ventaService.realizarVenta(3L, List.of(1L, 2L))
        );

        // Una venta rechazada no debe modificar stock ni guardar productos.
        org.junit.jupiter.api.Assertions.assertAll(
                () -> assertEquals(2, disponible.getStock()),
                () -> assertEquals(0, agotado.getStock()),
                () -> org.mockito.Mockito.verify(
                        productoRepository,
                        org.mockito.Mockito.never()
                ).save(any(Producto.class)),
                () -> verifyNoInteractions(ventaRepository)
        );
    }

    @Test
    void obtieneUnaVentaExistente() {
        Venta venta = Venta.builder().id(10L).build();

        when(ventaRepository.findById(10L))
                .thenReturn(Optional.of(venta));

        Optional<Venta> resultado = ventaService.obtenerVentaPorId(10L);

        assertTrue(resultado.isPresent());
        org.junit.jupiter.api.Assertions.assertSame(
                venta, resultado.orElseThrow()
        );
        verify(ventaRepository).findById(10L);
    }

    @Test
    void devuelveOptionalVacioCuandoLaVentaNoExiste() {
        when(ventaRepository.findById(99L))
                .thenReturn(Optional.empty());

        Optional<Venta> resultado = ventaService.obtenerVentaPorId(99L);

        assertTrue(resultado.isEmpty());
        verify(ventaRepository).findById(99L);
    }

    @Test
    void consultaLasVentasDelUsuarioSolicitado() {
        Venta venta = Venta.builder()
                .id(10L)
                .usuario(usuarioValido())
                .build();

        List<Venta> ventas = List.of(venta);

        when(ventaRepository.findByUsuarioId(3L))
                .thenReturn(ventas);

        List<Venta> resultado = ventaService.listarVentasPorUsuario(3L);

        // Comprobamos el resultado y el usuario enviado al repositorio.
        org.junit.jupiter.api.Assertions.assertSame(ventas, resultado);
        verify(ventaRepository).findByUsuarioId(3L);
    }

    @Test
    void devuelveListaVaciaCuandoNoHayVentasRegistradas() {
        when(ventaRepository.findAll()).thenReturn(List.of());

        List<Venta> resultado = ventaService.listarTodasLasVentas();

        assertTrue(resultado.isEmpty());
        verify(ventaRepository).findAll();
    }

}