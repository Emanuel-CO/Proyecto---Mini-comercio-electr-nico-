package com.mercadotrust.backend.controller;

import com.mercadotrust.backend.dto.CarritoItemDto;
import com.mercadotrust.backend.dto.OrdenCreateDto;
import com.mercadotrust.backend.dto.PedidoResponseDto;
import com.mercadotrust.backend.entity.DetallePedido;
import com.mercadotrust.backend.entity.Pedido;
import com.mercadotrust.backend.entity.Producto;
import com.mercadotrust.backend.entity.Usuario;
import com.mercadotrust.backend.exception.ConflictException;
import com.mercadotrust.backend.exception.ResourceNotFoundException;
import com.mercadotrust.backend.exception.StockInsuficienteException;
import com.mercadotrust.backend.repository.PedidoRepository;
import com.mercadotrust.backend.repository.ProductoRepository;
import com.mercadotrust.backend.repository.UsuarioRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@RestController
@Tag(name = "Órdenes", description = "Creación y seguimiento de órdenes para clientes y administración")
@SecurityRequirement(name = "BearerAuth")
public class OrdenController {

    private static final BigDecimal UMBRAL_ENVIO_GRATIS = new BigDecimal("150000");
    private static final BigDecimal TARIFA_ENVIO_ESTANDAR = new BigDecimal("12000");
    private static final Set<String> VALID_PAYMENT_METHODS = Set.of(
            "CONTRAENTREGA",
            "TRANSFERENCIA_NEQUI",
            "TARJETA_CREDITO_DEMO"
    );
    private static final Set<String> VALID_ORDER_STATES = Set.of(
            "PENDIENTE",
            "PAGADO",
            "EN_PREPARACION",
            "ENVIADO",
            "ENTREGADO",
            "CANCELADO"
    );

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;
    private final UsuarioRepository usuarioRepository;

    public OrdenController(
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository,
            UsuarioRepository usuarioRepository
    ) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @PostMapping("/api/ordenes")
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    @Transactional
    @Operation(summary = "Crear y confirmar nueva orden de compra con descuento de inventario atómico")
    public ResponseEntity<PedidoResponseDto> crearOrden(
            @Valid @RequestBody OrdenCreateDto dto,
            Authentication authentication
    ) {
        String correo = authentication.getName();
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no autenticado"));

        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new IllegalArgumentException("El carrito no contiene productos");
        }

        String metodoPago = dto.getMetodoPago().trim().toUpperCase();
        if (!VALID_PAYMENT_METHODS.contains(metodoPago)) {
            throw new IllegalArgumentException("Método de pago inválido. Permitidos: CONTRAENTREGA, TRANSFERENCIA_NEQUI, TARJETA_CREDITO_DEMO");
        }

        // Consolidar cantidades por productoId
        Map<Integer, Integer> consolidatedItems = new LinkedHashMap<>();
        for (CarritoItemDto itemDto : dto.getItems()) {
            if (itemDto.getProductoId() == null || itemDto.getCantidad() == null || itemDto.getCantidad() <= 0) {
                throw new IllegalArgumentException("Cada artículo del carrito debe tener productoId y cantidad mayor a 0");
            }
            consolidatedItems.merge(itemDto.getProductoId(), itemDto.getCantidad(), Integer::sum);
        }

        Pedido pedido = new Pedido();
        pedido.setUsuario(usuario);
        pedido.setDireccionEntrega(dto.getDireccionEntrega().trim());
        pedido.setTelefonoContacto(dto.getTelefonoContacto().trim());
        pedido.setMetodoPago(metodoPago);
        pedido.setEstado("TARJETA_CREDITO_DEMO".equals(metodoPago) ? "PAGADO" : "PENDIENTE");

        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String randomSuffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        pedido.setCodigoOrden("ORD-" + timestamp + "-" + randomSuffix);

        BigDecimal subtotalAcumulado = BigDecimal.ZERO;

        for (Map.Entry<Integer, Integer> entry : consolidatedItems.entrySet()) {
            Integer productoId = entry.getKey();
            Integer cantidad = entry.getValue();

            Producto producto = productoRepository.findById(productoId)
                    .orElseThrow(() -> new ResourceNotFoundException("Producto con ID " + productoId + " no encontrado"));

            if ("INACTIVO".equalsIgnoreCase(producto.getEstado())) {
                throw new ConflictException("El producto '" + producto.getNombre() + "' no está disponible actualmente.");
            }

            if (producto.getStock() < cantidad) {
                throw new StockInsuficienteException(
                        "Stock insuficiente para el producto '" + producto.getNombre() +
                                "'. Disponibles: " + producto.getStock() + ", Solicitados: " + cantidad
                );
            }

            // Descontar inventario atómicamente
            producto.setStock(producto.getStock() - cantidad);
            if (producto.getStock() == 0) {
                producto.setEstado("AGOTADO");
            }
            productoRepository.save(producto);

            DetallePedido detalle = new DetallePedido();
            detalle.setPedido(pedido);
            detalle.setProducto(producto);
            detalle.setProductoNombre(producto.getNombre());
            detalle.setProductoSku(producto.getSku());
            detalle.setProductoImagenUrl(producto.getImagenUrl());
            detalle.setCantidad(cantidad);
            detalle.setPrecioUnitarioHistorico(producto.getPrecio());

            BigDecimal subtotalLinea = producto.getPrecio().multiply(BigDecimal.valueOf(cantidad));
            detalle.setSubtotalLinea(subtotalLinea);
            subtotalAcumulado = subtotalAcumulado.add(subtotalLinea);

            pedido.getDetalles().add(detalle);
        }

        pedido.setSubtotal(subtotalAcumulado);
        pedido.setImpuestos(BigDecimal.ZERO);

        if (subtotalAcumulado.compareTo(UMBRAL_ENVIO_GRATIS) >= 0) {
            pedido.setCostoEnvio(BigDecimal.ZERO);
        } else {
            pedido.setCostoEnvio(TARIFA_ENVIO_ESTANDAR);
        }

        pedido.setTotal(pedido.getSubtotal().add(pedido.getCostoEnvio()));

        Pedido pedidoGuardado = pedidoRepository.save(pedido);
        return ResponseEntity.status(HttpStatus.CREATED).body(PedidoResponseDto.fromEntity(pedidoGuardado));
    }

    @GetMapping("/api/ordenes/mis-ordenes")
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    @Operation(summary = "Historial de órdenes del cliente autenticado")
    public ResponseEntity<List<PedidoResponseDto>> obtenerMisOrdenes(Authentication authentication) {
        String correo = authentication.getName();
        Usuario usuario = usuarioRepository.findByCorreo(correo)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no autenticado"));

        List<PedidoResponseDto> ordenes = pedidoRepository.findByUsuarioIdOrderByCreatedAtDesc(usuario.getId())
                .stream()
                .map(PedidoResponseDto::fromEntity)
                .toList();
        return ResponseEntity.ok(ordenes);
    }

    @GetMapping("/api/ordenes/{id}")
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    @Operation(summary = "Detalle completo de una orden por ID")
    public ResponseEntity<PedidoResponseDto> obtenerOrdenPorId(@PathVariable Integer id, Authentication authentication) {
        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Orden no encontrada con ID: " + id));

        String correo = authentication.getName();
        boolean esAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        if (!esAdmin && !pedido.getUsuario().getCorreo().equalsIgnoreCase(correo)) {
            throw new AccessDeniedException("No tiene permisos para ver esta orden");
        }

        return ResponseEntity.ok(PedidoResponseDto.fromEntity(pedido));
    }

    @PatchMapping("/api/ordenes/{id}/cancelar")
    @PreAuthorize("hasAnyRole('CLIENTE', 'ADMIN')")
    @Transactional
    @Operation(summary = "Cancelar orden propia en estado PENDIENTE y restituir inventario")
    public ResponseEntity<PedidoResponseDto> cancelarMiOrden(@PathVariable Integer id, Authentication authentication) {
        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Orden no encontrada con ID: " + id));

        String correo = authentication.getName();
        if (!pedido.getUsuario().getCorreo().equalsIgnoreCase(correo)) {
            throw new AccessDeniedException("No tienes permiso para cancelar esta orden.");
        }

        if (!"PENDIENTE".equalsIgnoreCase(pedido.getEstado())) {
            throw new ConflictException("El pedido ya está en proceso o fue cerrado y no puede cancelarse.");
        }

        for (DetallePedido detalle : pedido.getDetalles()) {
            Producto p = detalle.getProducto();
            p.setStock(p.getStock() + detalle.getCantidad());
            if ("AGOTADO".equalsIgnoreCase(p.getEstado()) && p.getStock() > 0) {
                p.setEstado("ACTIVO");
            }
            productoRepository.save(p);
        }

        pedido.setEstado("CANCELADO");
        Pedido guardado = pedidoRepository.save(pedido);
        return ResponseEntity.ok(PedidoResponseDto.fromEntity(guardado));
    }

    @GetMapping("/api/admin/ordenes")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Listar todas las órdenes registradas en el sistema (Solo Admin)")
    public ResponseEntity<List<PedidoResponseDto>> listarTodasLasOrdenes(
            @RequestParam(required = false) String estado
    ) {
        List<PedidoResponseDto> list = pedidoRepository.findAll().stream()
                .filter(p -> estado == null || estado.isBlank() || "TODOS".equalsIgnoreCase(estado)
                        || estado.equalsIgnoreCase(p.getEstado()))
                .sorted(Comparator.comparing(Pedido::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(PedidoResponseDto::fromEntity)
                .toList();
        return ResponseEntity.ok(list);
    }

    @RequestMapping(
            value = "/api/admin/ordenes/{id}/estado",
            method = {RequestMethod.PUT, RequestMethod.PATCH}
    )
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    @Operation(summary = "Actualizar estado de una orden (Solo Admin)")
    public ResponseEntity<PedidoResponseDto> actualizarEstadoOrden(
            @PathVariable Integer id,
            @RequestParam(required = false) String estado,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String rawEstado = (estado != null && !estado.isBlank())
                ? estado
                : (body != null ? body.get("estado") : null);

        if (rawEstado == null || rawEstado.isBlank()) {
            throw new IllegalArgumentException("Debe indicar el nuevo estado de la orden.");
        }

        String nuevoEstado = rawEstado.trim().toUpperCase();
        if (!VALID_ORDER_STATES.contains(nuevoEstado)) {
            throw new IllegalArgumentException("Estado de orden inválido: " + nuevoEstado);
        }

        Pedido pedido = pedidoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Orden no encontrada con ID: " + id));

        String estadoAnterior = pedido.getEstado();
        if (estadoAnterior.equals(nuevoEstado)) {
            return ResponseEntity.ok(PedidoResponseDto.fromEntity(pedido));
        }

        if ("ENTREGADO".equals(estadoAnterior) || "CANCELADO".equals(estadoAnterior)) {
            throw new ConflictException("Un pedido en estado " + estadoAnterior + " está cerrado y no puede modificarse.");
        }
        if ("PENDIENTE".equals(nuevoEstado)) {
            throw new ConflictException("No es permitido revertir un pedido avanzado nuevamente a Pendiente.");
        }

        pedido.setEstado(nuevoEstado);

        if ("CANCELADO".equals(nuevoEstado)) {
            for (DetallePedido detalle : pedido.getDetalles()) {
                Producto p = detalle.getProducto();
                p.setStock(p.getStock() + detalle.getCantidad());
                if ("AGOTADO".equals(p.getEstado()) && p.getStock() > 0) {
                    p.setEstado("ACTIVO");
                }
                productoRepository.save(p);
            }
        }

        Pedido actualizado = pedidoRepository.save(pedido);
        return ResponseEntity.ok(PedidoResponseDto.fromEntity(actualizado));
    }
}
