package com.mercadotrust.backend.controller;

import com.mercadotrust.backend.dto.CategoriaDto;
import com.mercadotrust.backend.entity.Categoria;
import com.mercadotrust.backend.exception.ConflictException;
import com.mercadotrust.backend.exception.RecursoDuplicadoException;
import com.mercadotrust.backend.exception.ResourceNotFoundException;
import com.mercadotrust.backend.repository.CategoriaRepository;
import com.mercadotrust.backend.repository.ProductoRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/categorias")
@Tag(name = "Categorías Admin", description = "Gestión administrativa de categorías")
@SecurityRequirement(name = "BearerAuth")
public class CategoriaController {

    private final CategoriaRepository categoriaRepository;
    private final ProductoRepository productoRepository;

    public CategoriaController(
            CategoriaRepository categoriaRepository,
            ProductoRepository productoRepository
    ) {
        this.categoriaRepository = categoriaRepository;
        this.productoRepository = productoRepository;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Listar todas las categorías con conteo de productos")
    public ResponseEntity<List<CategoriaDto>> listarAdmin() {
        List<CategoriaDto> dtos = categoriaRepository.findAll().stream()
                .sorted(Comparator.comparing(Categoria::getId))
                .map(this::toDto)
                .collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Crear nueva categoría")
    public ResponseEntity<CategoriaDto> crear(@Valid @RequestBody CategoriaDto dto) {
        String nombreTrim = dto.getNombre().trim();
        boolean exists = categoriaRepository.findAll().stream()
                .anyMatch(c -> c.getNombre().equalsIgnoreCase(nombreTrim));
        if (exists) {
            throw new RecursoDuplicadoException("Ya existe una categoría con el nombre: " + nombreTrim);
        }

        Categoria cat = new Categoria();
        cat.setNombre(nombreTrim);
        cat.setDescripcion(dto.getDescripcion() != null ? dto.getDescripcion().trim() : "");
        cat.setEstado("INACTIVA".equalsIgnoreCase(dto.getEstado()) ? "INACTIVA" : "ACTIVA");

        Categoria saved = categoriaRepository.save(cat);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(saved));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Actualizar categoría existente")
    public ResponseEntity<CategoriaDto> actualizar(@PathVariable Integer id, @Valid @RequestBody CategoriaDto dto) {
        Categoria cat = categoriaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada con ID: " + id));

        String nombreTrim = dto.getNombre().trim();
        boolean dup = categoriaRepository.findAll().stream()
                .anyMatch(c -> !c.getId().equals(id) && c.getNombre().equalsIgnoreCase(nombreTrim));
        if (dup) {
            throw new RecursoDuplicadoException("Ya existe otra categoría con el nombre: " + nombreTrim);
        }

        cat.setNombre(nombreTrim);
        cat.setDescripcion(dto.getDescripcion() != null ? dto.getDescripcion().trim() : "");
        cat.setEstado("INACTIVA".equalsIgnoreCase(dto.getEstado()) ? "INACTIVA" : "ACTIVA");

        Categoria saved = categoriaRepository.save(cat);
        return ResponseEntity.ok(toDto(saved));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Eliminar categoría (bloqueado si tiene productos asociados)")
    public ResponseEntity<?> eliminar(@PathVariable Integer id) {
        Categoria cat = categoriaRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada con ID: " + id));

        if (!productoRepository.findByCategoriaId(id).isEmpty()) {
            throw new ConflictException("No es posible eliminar la categoría porque tiene productos asociados. Cambia su estado a Inactiva.");
        }

        categoriaRepository.delete(cat);
        return ResponseEntity.ok(Map.of("ok", true, "mensaje", "Categoría eliminada"));
    }

    private CategoriaDto toDto(Categoria c) {
        CategoriaDto dto = new CategoriaDto();
        dto.setId(c.getId());
        dto.setNombre(c.getNombre());
        dto.setDescripcion(c.getDescripcion());
        dto.setEstado(c.getEstado());
        dto.setTotalProductos((long) productoRepository.findByCategoriaId(c.getId()).size());
        return dto;
    }
}
