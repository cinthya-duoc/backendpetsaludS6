package com.petsalud.backendpetsalud.controller;

import com.petsalud.backendpetsalud.entity.Mascota;
import com.petsalud.backendpetsalud.service.MascotaService;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/mascotas")
public class MascotaController {

    @Autowired
    private MascotaService mascotaService;

    @PreAuthorize("hasAnyAuthority('VETERINARIO','ADMIN') or @propiedad.esUsuario(#propietarioId, authentication)")
    @PostMapping("/propietario/{propietarioId}")        // registrarMascota: un cliente solo registra mascotas a su nombre
    public ResponseEntity<Mascota> registrarMascota(@PathVariable Long propietarioId, @Valid @RequestBody Mascota mascota) {
        Mascota nuevaMascota = mascotaService.registrarMascota(mascota, propietarioId);
        return ResponseEntity.ok(nuevaMascota);
    }

    @PreAuthorize("hasAnyAuthority('VETERINARIO','ADMIN') or @propiedad.esDuenoDeMascota(#id, authentication)")
    @GetMapping("/{id}")                                // obtenerMascotaPorId
    public ResponseEntity<Mascota> obtenerMascotaPorId(@PathVariable Long id) {
        return mascotaService.obtenerMascotaPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PreAuthorize("hasAnyAuthority('VETERINARIO','ADMIN') or @propiedad.esDuenoDeMascota(#id, authentication)")
    @PutMapping("/{id}")                                // actualizarMascota
    public ResponseEntity<Mascota> actualizarMascota(@PathVariable Long id, @Valid @RequestBody Mascota mascota) {
        Mascota mascotaActualizada = mascotaService.actualizarMascota(id, mascota);
        return ResponseEntity.ok(mascotaActualizada);
    }

    @PreAuthorize("hasAuthority('ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarMascota(@PathVariable Long id) {
        mascotaService.eliminarMascota(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyAuthority('VETERINARIO','ADMIN') or @propiedad.esUsuario(#propietarioId, authentication)")
    @GetMapping("/propietario/{propietarioId}")         // listarMascotasPorPropietario
    public ResponseEntity<List<Mascota>> listarMascotasPorPropietario(@PathVariable Long propietarioId) {
        List<Mascota> mascotas = mascotaService.listarMascotasPorPropietario(propietarioId);
        return ResponseEntity.ok(mascotas);
    }
}
