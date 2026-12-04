package com.mercadotrust.backend.controller;

import com.mercadotrust.backend.dto.ProductoDto;
import com.mercadotrust.backend.entity.Categoria;
import com.mercadotrust.backend.entity.Producto;
import com.mercadotrust.backend.exception.ConflictException;
import com.mercadotrust.backend.exception.RecursoDuplicadoException;
import com.mercadotrust.backend.exception.ResourceNotFoundException;
import com.mercadotrust.backend.repository.CategoriaRepository;
import com.mercadotrust.backend.repository.DetallePedidoRepository;
import com.mercadotrust.backend.repository.ProductoRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Collator;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RestController
@Tag(name = "Productos", description = "Catálogo comercial público y administración de inventario")
public class ProductoController {

    private static final Pattern DATA_URL_PATTERN =
            Pattern.compile("^data:image/(png|jpeg|jpg|webp);base64,(.+)$", Pattern.CASE_INSENSITIVE);

    private final ProductoRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final DetallePedidoRepository detallePedidoRepository;

    public ProductoController(
            ProductoRepository productoRepository,
            CategoriaRepository categoriaRepository,
            DetallePedidoRepository detallePedidoRepository
    ) {
        this.productoRepository = productoRepository;
        this.categoriaRepository = categoriaRepository;
        this.detallePedidoRepository = detallePedidoRepository;
    }

    @GetMapping("/api/productos")
    @Operation(summary = "Listar catálogo de productos (Público)")
    public ResponseEntity<List<ProductoDto>> listarProductos(
            @RequestParam(required = false) Integer categoriaId,
            @RequestParam(required = false) String estado,
            @RequestParam(required = false) String q,
            @RequestParam(required = false, defaultValue = "relevancia") String sort
    ) {
        List<Producto> productos = productoRepository.findAll();

        String query = q != null ? q.trim().toLowerCase() : "";

        List<ProductoDto> dtos = productos.stream()
                .filter(p -> {
                    // Solo categorías activas en vitrina pública
                    if (p.getCategoria() == null || !"ACTIVA".equalsIgnoreCase(p.getCategoria().getEstado())) {
                        return false;
                    }
                    if (estado != null && !estado.isBlank()) {
                        if (!estado.equalsIgnoreCase(p.getEstado())) {
                            return false;
                        }
                    } else {
                        // Por defecto en catálogo público se muestran ACTIVO y AGOTADO (no INACTIVO)
                        if ("INACTIVO".equalsIgnoreCase(p.getEstado())) {
                            return false;
                        }
                    }
                    if (categoriaId != null && !categoriaId.equals(p.getCategoria().getId())) {
                        return false;
                    }
                    if (!query.isEmpty()) {
                        String nombre = p.getNombre() != null ? p.getNombre().toLowerCase() : "";
                        String desc = p.getDescripcion() != null ? p.getDescripcion().toLowerCase() : "";
                        String sku = p.getSku() != null ? p.getSku().toLowerCase() : "";
                        String cat = p.getCategoria().getNombre() != null ? p.getCategoria().getNombre().toLowerCase() : "";
                        return nombre.contains(query) || desc.contains(query) || sku.contains(query) || cat.contains(query);
                    }
                    return true;
                })
                .map(this::mapToDto)
                .collect(Collectors.toList());

        if ("precio_asc".equalsIgnoreCase(sort)) {
            dtos.sort(Comparator.comparing(ProductoDto::getPrecio));
        } else if ("precio_desc".equalsIgnoreCase(sort)) {
            dtos.sort(Comparator.comparing(ProductoDto::getPrecio).reversed());
        } else if ("nombre".equalsIgnoreCase(sort)) {
            Collator esCollator = Collator.getInstance(new Locale("es", "CO"));
            dtos.sort((a, b) -> esCollator.compare(a.getNombre(), b.getNombre()));
        } else {
            dtos.sort(Comparator.comparing(ProductoDto::getId));
        }

        return ResponseEntity.ok(dtos);
    }

    @GetMapping("/api/productos/{id}")
    @Operation(summary = "Obtener detalle de un producto por ID (Público)")
    public ResponseEntity<ProductoDto> obtenerProducto(@PathVariable Integer id) {
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + id));
        return ResponseEntity.ok(mapToDto(producto));
    }

    @GetMapping("/api/productos/categorias")
    @Operation(summary = "Listar categorías disponibles (Público)")
    public ResponseEntity<List<Categoria>> listarCategorias() {
        return ResponseEntity.ok(categoriaRepository.findByEstado("ACTIVA"));
    }

    @GetMapping("/api/admin/productos")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "BearerAuth")
    @Operation(summary = "Listar todos los productos incluidos inactivos (Exclusivo Administrador)")
    public ResponseEntity<List<ProductoDto>> listarProductosAdmin() {
        List<ProductoDto> dtos = productoRepository.findAll().stream()
                .sorted(Comparator.comparing(Producto::getId))
                .map(this::mapToDto)
                .collect(Collectors.toList());
        return ResponseEntity.ok(dtos);
    }

    @PostMapping("/api/productos")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "BearerAuth")
    @Operation(summary = "Crear nuevo producto (Exclusivo Administrador)")
    public ResponseEntity<ProductoDto> crearProducto(@Valid @RequestBody ProductoDto dto) {
        Categoria categoria = categoriaRepository.findById(dto.getCategoriaId())
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada con ID: " + dto.getCategoriaId()));

        String normalizedSku = dto.getSku().trim().toUpperCase();
        if (productoRepository.findBySku(normalizedSku).isPresent()) {
            throw new RecursoDuplicadoException("Ya existe un producto con el SKU: " + normalizedSku);
        }

        Producto producto = new Producto();
        producto.setCategoria(categoria);
        producto.setSku(normalizedSku);
        producto.setNombre(dto.getNombre().trim());
        producto.setDescripcion(dto.getDescripcion() != null ? dto.getDescripcion().trim() : "");
        producto.setPrecio(dto.getPrecio());
        producto.setStock(dto.getStock());
        producto.setImagenUrl(
                (dto.getImagenUrl() != null && !dto.getImagenUrl().isBlank())
                        ? dto.getImagenUrl().trim()
                        : "/src/assets/images/product_cafe_huila_1794578223184.jpg"
        );
        producto.setEstado(dto.getEstado() != null ? dto.getEstado() : "ACTIVO");

        Producto guardado = productoRepository.save(producto);
        return ResponseEntity.status(HttpStatus.CREATED).body(mapToDto(guardado));
    }

    @PutMapping("/api/productos/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "BearerAuth")
    @Operation(summary = "Actualizar producto existente (Exclusivo Administrador)")
    public ResponseEntity<ProductoDto> actualizarProducto(@PathVariable Integer id, @Valid @RequestBody ProductoDto dto) {
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + id));

        Categoria categoria = categoriaRepository.findById(dto.getCategoriaId())
                .orElseThrow(() -> new ResourceNotFoundException("Categoría no encontrada con ID: " + dto.getCategoriaId()));

        String normalizedSku = dto.getSku().trim().toUpperCase();
        productoRepository.findBySku(normalizedSku).ifPresent(existente -> {
            if (!existente.getId().equals(id)) {
                throw new RecursoDuplicadoException("Ya existe otro producto con el SKU: " + normalizedSku);
            }
        });

        producto.setCategoria(categoria);
        producto.setSku(normalizedSku);
        producto.setNombre(dto.getNombre().trim());
        producto.setDescripcion(dto.getDescripcion() != null ? dto.getDescripcion().trim() : "");
        producto.setPrecio(dto.getPrecio());
        producto.setStock(dto.getStock());
        if (dto.getImagenUrl() != null && !dto.getImagenUrl().isBlank()) {
            producto.setImagenUrl(dto.getImagenUrl().trim());
        }
        if (dto.getEstado() != null && !dto.getEstado().isBlank()) {
            producto.setEstado(dto.getEstado());
        }

        Producto actualizado = productoRepository.save(producto);
        return ResponseEntity.ok(mapToDto(actualizado));
    }

    @DeleteMapping("/api/productos/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "BearerAuth")
    @Operation(summary = "Eliminar o desactivar producto (Exclusivo Administrador)")
    public ResponseEntity<?> eliminarProducto(@PathVariable Integer id) {
        Producto producto = productoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Producto no encontrado con ID: " + id));

        if (detallePedidoRepository.existsByProductoId(id)) {
            throw new ConflictException("No se puede eliminar el producto '" + producto.getNombre() + "' porque tiene órdenes de compra asociadas en el historial. Puede marcarlo como INACTIVO.");
        }

        producto.setEstado("INACTIVO");
        productoRepository.save(producto);
        return ResponseEntity.ok(Map.of("mensaje", "Producto marcado como inactivo"));
    }

    @PostMapping("/api/admin/upload")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "BearerAuth")
    @Operation(summary = "Subir imagen de producto (máximo 2 MB, PNG/JPG/WEBP)")
    public ResponseEntity<?> subirImagen(@RequestBody Map<String, String> payload) throws IOException {
        String filename = payload.getOrDefault("filename", "producto");
        String dataUrl = payload.get("dataUrl");
        if (dataUrl == null || dataUrl.isBlank()) {
            throw new IllegalArgumentException("Archivo de imagen inválido.");
        }

        Matcher matcher = DATA_URL_PATTERN.matcher(dataUrl);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Formato de imagen no soportado. Usa PNG, JPG o WEBP.");
        }

        String ext = matcher.group(1).equalsIgnoreCase("jpeg") ? "jpg" : matcher.group(1).toLowerCase();
        byte[] bytes = Base64.getDecoder().decode(matcher.group(2));
        if (bytes.length > 2 * 1024 * 1024) {
            throw new IllegalArgumentException("La imagen supera el límite máximo permitido de 2 MB.");
        }

        String safeBase = filename.replaceAll("[^a-zA-Z0-9_-]", "_");
        if (safeBase.length() > 32) {
            safeBase = safeBase.substring(0, 32);
        }
        String outName = safeBase + "_" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;

        Path uploadDir = Paths.get("uploads").toAbsolutePath().normalize();
        Files.createDirectories(uploadDir);
        Files.write(uploadDir.resolve(outName), bytes);

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("imagenUrl", "/uploads/" + outName));
    }

    private ProductoDto mapToDto(Producto p) {
        ProductoDto dto = new ProductoDto();
        dto.setId(p.getId());
        dto.setCategoriaId(p.getCategoria().getId());
        dto.setCategoriaNombre(p.getCategoria().getNombre());
        dto.setSku(p.getSku());
        dto.setNombre(p.getNombre());
        dto.setDescripcion(p.getDescripcion());
        dto.setPrecio(p.getPrecio());
        dto.setStock(p.getStock());
        dto.setImagenUrl(p.getImagenUrl());
        dto.setEstado(p.getEstado());
        return dto;
    }
}
