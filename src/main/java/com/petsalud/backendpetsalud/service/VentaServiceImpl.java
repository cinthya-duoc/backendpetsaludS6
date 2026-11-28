package com.petsalud.backendpetsalud.service;

import com.petsalud.backendpetsalud.entity.Producto;
import com.petsalud.backendpetsalud.entity.Usuario;
import com.petsalud.backendpetsalud.entity.Venta;
import com.petsalud.backendpetsalud.repository.ProductoRepository;
import com.petsalud.backendpetsalud.repository.UsuarioRepository;
import com.petsalud.backendpetsalud.repository.VentaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Aplica las reglas de venta y construye el registro con el usuario,
 * los productos y el total calculado a partir de sus precios.
 */
@Service
public class VentaServiceImpl implements VentaService {

    @Autowired
    private VentaRepository ventaRepository;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ProductoRepository productoRepository;

    @Override
    public Venta realizarVenta(Long usuarioId, List<Long> productosIds) {
        if (productosIds == null || productosIds.isEmpty()) {
            throw new IllegalArgumentException("La venta requiere al menos un producto");
        }

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));

        // Una ficha ya guardada puede estar incompleta. Se valida antes de consultar o descontar stock.
        if (!StringUtils.hasText(usuario.getNombre())
                || !StringUtils.hasText(usuario.getApellido())
                || !StringUtils.hasText(usuario.getEmail())
                || !StringUtils.hasText(usuario.getDireccion())) {
            throw new IllegalArgumentException("El usuario tiene datos incompletos");
        }

        List<Producto> productos = productoRepository.findAllById(productosIds);

        if (productos.size() != productosIds.size()) {
            throw new IllegalArgumentException("Algunos productos no fueron encontrados");
        }

        // Primero validamos todos los productos.
        // Si alguno está agotado, rechazamos sin modificar el inventario.
                for (Producto producto : productos) {
                    if (producto.getStock() <= 0) {
                        throw new IllegalArgumentException(
                                "El producto " + producto.getNombre()
                                        + " no tiene stock disponible"
                        );
                    }
                }

        // Solo después de validar toda la compra descontamos el stock.
                BigDecimal total = BigDecimal.ZERO;

                for (Producto producto : productos) {
                    producto.setStock(producto.getStock() - 1);
                    productoRepository.save(producto);

                    total = total.add(producto.getPrecio());
                }

        Venta venta = Venta.builder()
                .usuario(usuario)
                .productos(productos)
                .total(total)
                .fecha(LocalDateTime.now())
                .build();

        return ventaRepository.save(venta);
    }

    @Override
    public Optional<Venta> obtenerVentaPorId(Long id) {
        return ventaRepository.findById(id);
    }

    @Override
    public List<Venta> listarVentasPorUsuario(Long usuarioId) {
        return ventaRepository.findByUsuarioId(usuarioId);
    }

    @Override
    public List<Venta> listarTodasLasVentas() {
        return ventaRepository.findAll();
    }
}

