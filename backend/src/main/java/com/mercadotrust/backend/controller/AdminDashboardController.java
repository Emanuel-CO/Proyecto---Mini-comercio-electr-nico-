package com.mercadotrust.backend.controller;

import com.mercadotrust.backend.entity.DetallePedido;
import com.mercadotrust.backend.entity.Pedido;
import com.mercadotrust.backend.entity.Producto;
import com.mercadotrust.backend.repository.PedidoRepository;
import com.mercadotrust.backend.repository.ProductoRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.*;

@RestController
@RequestMapping("/api/admin/dashboard")
@Tag(name = "Dashboard Admin", description = "KPIs financieros y alertas de inventario")
@SecurityRequirement(name = "BearerAuth")
public class AdminDashboardController {

    private final PedidoRepository pedidoRepository;
    private final ProductoRepository productoRepository;

    public AdminDashboardController(
            PedidoRepository pedidoRepository,
            ProductoRepository productoRepository
    ) {
        this.pedidoRepository = pedidoRepository;
        this.productoRepository = productoRepository;
    }

    @GetMapping("/kpis")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Calcular KPIs de ventas, estado de órdenes y alertas de stock")
    public ResponseEntity<Map<String, Object>> obtenerKpis(
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta
    ) {
        LocalDate now = LocalDate.now();
        String desdeStr = (desde != null && !desde.isBlank()) ? desde : now.withDayOfMonth(1).toString();
        String hastaStr = (hasta != null && !hasta.isBlank()) ? hasta : now.withDayOfMonth(now.lengthOfMonth()).toString();

        OffsetDateTime startDt = LocalDate.parse(desdeStr).atStartOfDay().atOffset(ZoneOffset.ofHours(-5));
        OffsetDateTime endDt = LocalDate.parse(hastaStr).atTime(23, 59, 59, 999_999_999).atOffset(ZoneOffset.ofHours(-5));

        List<Pedido> ordersInRange = pedidoRepository.findAll().stream()
                .filter(p -> {
                    OffsetDateTime created = p.getCreatedAt();
                    if (created == null) return true;
                    return !created.isBefore(startDt) && !created.isAfter(endDt);
                })
                .toList();

        Map<String, Integer> pedidosPorEstado = new LinkedHashMap<>();
        for (String st : List.of("PENDIENTE", "PAGADO", "EN_PREPARACION", "ENVIADO", "ENTREGADO", "CANCELADO")) {
            pedidosPorEstado.put(st, 0);
        }
        for (Pedido o : ordersInRange) {
            pedidosPorEstado.merge(o.getEstado(), 1, Integer::sum);
        }

        List<Pedido> validOrders = ordersInRange.stream()
                .filter(o -> !"CANCELADO".equalsIgnoreCase(o.getEstado()))
                .toList();

        BigDecimal ingresosTotalesCOP = validOrders.stream()
                .map(Pedido::getTotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int totalPedidosValidos = validOrders.size();
        BigDecimal ticketPromedioCOP = totalPedidosValidos > 0
                ? ingresosTotalesCOP.divide(BigDecimal.valueOf(totalPedidosValidos), 0, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // Top 5 productos más vendidos
        Map<Integer, Map<String, Object>> prodStats = new HashMap<>();
        for (Pedido o : validOrders) {
            for (DetallePedido det : o.getDetalles()) {
                Producto prod = det.getProducto();
                if (prod == null) continue;
                Integer pid = prod.getId();
                Map<String, Object> entry = prodStats.computeIfAbsent(pid, k -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("productoId", pid);
                    m.put("sku", det.getProductoSku());
                    m.put("nombre", det.getProductoNombre());
                    m.put("categoriaNombre", prod.getCategoria() != null ? prod.getCategoria().getNombre() : "General");
                    m.put("unidadesVendidas", 0);
                    m.put("ingresosCOP", BigDecimal.ZERO);
                    return m;
                });
                entry.put("unidadesVendidas", ((Integer) entry.get("unidadesVendidas")) + det.getCantidad());
                entry.put("ingresosCOP", ((BigDecimal) entry.get("ingresosCOP")).add(det.getSubtotalLinea()));
            }
        }

        List<Map<String, Object>> top5Productos = prodStats.values().stream()
                .sorted((a, b) -> Integer.compare((Integer) b.get("unidadesVendidas"), (Integer) a.get("unidadesVendidas")))
                .limit(5)
                .toList();

        // Productos con stock bajo (<= 5)
        List<Map<String, Object>> productosBajoStock = productoRepository.findAll().stream()
                .filter(p -> !"INACTIVO".equalsIgnoreCase(p.getEstado()) && p.getStock() <= 5)
                .sorted(Comparator.comparing(Producto::getStock))
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", p.getId());
                    m.put("sku", p.getSku());
                    m.put("nombre", p.getNombre());
                    m.put("categoriaNombre", p.getCategoria() != null ? p.getCategoria().getNombre() : "General");
                    m.put("stock", p.getStock());
                    m.put("precio", p.getPrecio());
                    m.put("estado", p.getEstado());
                    return m;
                })
                .toList();

        // Ventas recientes por día
        Map<String, Map<String, Object>> dailyMap = new TreeMap<>();
        for (Pedido o : validOrders) {
            String day = o.getCreatedAt() != null ? o.getCreatedAt().toLocalDate().toString() : LocalDate.now().toString();
            Map<String, Object> cur = dailyMap.computeIfAbsent(day, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("fecha", day);
                m.put("ingresosCOP", BigDecimal.ZERO);
                m.put("pedidos", 0);
                return m;
            });
            cur.put("ingresosCOP", ((BigDecimal) cur.get("ingresosCOP")).add(o.getTotal()));
            cur.put("pedidos", ((Integer) cur.get("pedidos")) + 1);
        }

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("desde", desdeStr);
        resp.put("hasta", hastaStr);
        resp.put("ingresosTotalesCOP", ingresosTotalesCOP);
        resp.put("totalPedidosValidos", totalPedidosValidos);
        resp.put("ticketPromedioCOP", ticketPromedioCOP);
        resp.put("totalProductosBajoStock", productosBajoStock.size());
        resp.put("pedidosPorEstado", pedidosPorEstado);
        resp.put("top5Productos", top5Productos);
        resp.put("productosBajoStock", productosBajoStock);
        resp.put("ventasRecientes", new ArrayList<>(dailyMap.values()));

        return ResponseEntity.ok(resp);
    }
}
