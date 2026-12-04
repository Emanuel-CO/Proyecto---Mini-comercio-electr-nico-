package com.mercadotrust.backend.dto;

import com.mercadotrust.backend.entity.DetallePedido;
import com.mercadotrust.backend.entity.Pedido;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public class PedidoResponseDto {

    private Integer id;
    private String codigoOrden;
    private Integer usuarioId;
    private String clienteNombre;
    private String clienteCorreo;
    private OffsetDateTime fechaPedido;
    private String direccionEntrega;
    private String telefonoContacto;
    private String metodoPago;
    private BigDecimal subtotal;
    private BigDecimal impuestos;
    private BigDecimal costoEnvio;
    private BigDecimal total;
    private String estado;
    private List<DetalleItemDto> items;

    public static class DetalleItemDto {
        private Integer id;
        private Integer pedidoId;
        private Integer productoId;
        private String productoNombre;
        private String productoSku;
        private String productoImagenUrl;
        private Integer cantidad;
        private BigDecimal precioUnitarioHistorico;
        private BigDecimal subtotalLinea;

        public static DetalleItemDto fromEntity(DetallePedido d, Integer pedidoId) {
            DetalleItemDto dto = new DetalleItemDto();
            dto.id = d.getId();
            dto.pedidoId = pedidoId;
            dto.productoId = d.getProducto() != null ? d.getProducto().getId() : null;
            dto.productoNombre = d.getProductoNombre();
            dto.productoSku = d.getProductoSku();
            dto.productoImagenUrl = d.getProductoImagenUrl();
            dto.cantidad = d.getCantidad();
            dto.precioUnitarioHistorico = d.getPrecioUnitarioHistorico();
            dto.subtotalLinea = d.getSubtotalLinea();
            return dto;
        }

        public Integer getId() { return id; }
        public Integer getPedidoId() { return pedidoId; }
        public Integer getProductoId() { return productoId; }
        public String getProductoNombre() { return productoNombre; }
        public String getProductoSku() { return productoSku; }
        public String getProductoImagenUrl() { return productoImagenUrl; }
        public Integer getCantidad() { return cantidad; }
        public BigDecimal getPrecioUnitarioHistorico() { return precioUnitarioHistorico; }
        public BigDecimal getSubtotalLinea() { return subtotalLinea; }
    }

    public static PedidoResponseDto fromEntity(Pedido p) {
        PedidoResponseDto dto = new PedidoResponseDto();
        dto.id = p.getId();
        dto.codigoOrden = p.getCodigoOrden();
        if (p.getUsuario() != null) {
            dto.usuarioId = p.getUsuario().getId();
            dto.clienteNombre = p.getUsuario().getNombresCompletos();
            dto.clienteCorreo = p.getUsuario().getCorreo();
        }
        dto.fechaPedido = p.getCreatedAt();
        dto.direccionEntrega = p.getDireccionEntrega();
        dto.telefonoContacto = p.getTelefonoContacto();
        dto.metodoPago = p.getMetodoPago();
        dto.subtotal = p.getSubtotal();
        dto.impuestos = p.getImpuestos();
        dto.costoEnvio = p.getCostoEnvio();
        dto.total = p.getTotal();
        dto.estado = p.getEstado();
        dto.items = p.getDetalles().stream()
                .map(d -> DetalleItemDto.fromEntity(d, p.getId()))
                .toList();
        return dto;
    }

    public Integer getId() { return id; }
    public String getCodigoOrden() { return codigoOrden; }
    public Integer getUsuarioId() { return usuarioId; }
    public String getClienteNombre() { return clienteNombre; }
    public String getClienteCorreo() { return clienteCorreo; }
    public OffsetDateTime getFechaPedido() { return fechaPedido; }
    public String getDireccionEntrega() { return direccionEntrega; }
    public String getTelefonoContacto() { return telefonoContacto; }
    public String getMetodoPago() { return metodoPago; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getImpuestos() { return impuestos; }
    public BigDecimal getCostoEnvio() { return costoEnvio; }
    public BigDecimal getTotal() { return total; }
    public String getEstado() { return estado; }
    public List<DetalleItemDto> getItems() { return items; }
}
