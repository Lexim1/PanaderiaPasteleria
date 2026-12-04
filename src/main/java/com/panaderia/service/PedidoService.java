package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.CAJERO;

@Service @RequiredArgsConstructor
public class PedidoService {
    private final PedidoRepository pedidos;
    private final EmpresaContexto ctx;
    private final OperacionSoporte s;
    private final ExistenciasService existencias;
    private final NotificacionesPedidoService notificaciones;

    public List<Pedido> listar() { return pedidos.findByEmpresaIdOrderByFechaCreacionDesc(ctx.empresaId()); }

    public Pedido obtener(Long id) {
        return pedidos.buscarDetalle(id, ctx.empresaId()).orElseThrow(() -> new NoSuchElementException("Pedido no encontrado"));
    }

    @Transactional(readOnly=true)
    public Page<PedidoResumenRespuesta> buscar(Pedido.Estado estado, LocalDate desde, LocalDate hasta, Pageable pagina) {
        if (desde != null && hasta != null && hasta.isBefore(desde))
            throw new IllegalArgumentException("La fecha hasta debe ser igual o posterior a desde");
        return pedidos.buscar(ctx.empresaId(), estado, desde == null ? null : desde.atStartOfDay(),
                hasta == null ? null : hasta.plusDays(1).atStartOfDay(), pagina).map(PedidoResumenRespuesta::desde);
    }

    @Transactional(readOnly=true)
    public PedidoRespuesta detalle(Long id) { return PedidoRespuesta.desde(obtener(id)); }

    @Transactional
    public PedidoRespuesta crearRespuesta(PedidoDto d) { return PedidoRespuesta.desde(crear(d)); }

    @Transactional
    public Pedido crear(PedidoDto d) {
        s.iniciar(CAJERO);
        var pedido = preparar(d);
        boolean reserva = !Boolean.FALSE.equals(d.reservarStock());
        if (reserva) reservar(pedido);
        var guardado = pedidos.save(pedido);
        notificaciones.cambio(guardado,"Registrado");
        s.auditar("PEDIDOS", "CREAR", guardado.getId(), reserva ? "Con reserva de existencias" : "Encargo para producción");
        return guardado;
    }

    private Pedido preparar(PedidoDto d) {
        if (d.modalidad() == Pedido.Modalidad.DELIVERY && (d.direccionEntrega() == null || d.direccionEntrega().isBlank()))
            throw new IllegalArgumentException("La dirección es obligatoria para modalidad DELIVERY");
        if (d.items() == null || d.items().isEmpty()) throw new IllegalArgumentException("Debe incluir al menos un producto");
        if (d.modalidad() != Pedido.Modalidad.LOCAL && (d.contacto() == null || d.contacto().isBlank() || d.fechaEntrega() == null))
            throw new IllegalArgumentException("Los encargos y delivery requieren contacto y fecha de entrega");
        if (d.fechaEntrega() != null && d.fechaEntrega().isBefore(LocalDateTime.now()))
            throw new IllegalArgumentException("La entrega no puede estar en el pasado");
        boolean reserva = !Boolean.FALSE.equals(d.reservarStock());
        if (!reserva && d.modalidad() == Pedido.Modalidad.LOCAL)
            throw new IllegalArgumentException("Un pedido local requiere reservar existencias");
        var sucursal = d.sucursalId() == null ? null : s.configuracion(d.sucursalId(), ConfiguracionOperativa.Tipo.SUCURSAL);
        var almacen = existencias.almacen(d.almacenId(), d.sucursalId());
        var pedido = new Pedido();
        pedido.setEmpresa(ctx.usuario().getEmpresa());
        pedido.setUsuario(ctx.usuario());
        pedido.setSucursal(sucursal != null ? sucursal : almacen == null ? null : almacen.getSucursal());
        pedido.setAlmacen(almacen);
        pedido.setFechaEntrega(d.fechaEntrega());
        pedido.setPersonalizacion(d.personalizacion());
        pedido.setNombreCliente(d.nombreCliente());
        pedido.setContacto(d.contacto());
        pedido.setModalidad(d.modalidad());
        pedido.setDireccionEntrega(d.direccionEntrega());
        pedido.setReservaActiva(false);

        var cantidades = new TreeMap<Long,Integer>();
        for (var item : d.items()) {
            if (item.cantidad() <= 0) throw new IllegalArgumentException("La cantidad debe ser positiva");
            cantidades.merge(item.productoId(), item.cantidad(), Math::addExact);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (var linea : cantidades.entrySet()) {
            var producto = s.producto(linea.getKey());
            if (!producto.isActivo()) throw new NegocioException("El producto " + producto.etiqueta() + " está inactivo");
            var detalle = new DetallePedido();
            detalle.setPedido(pedido);
            detalle.setProducto(producto);
            detalle.setCantidad(linea.getValue());
            detalle.setPrecioUnitario(producto.getPrecio());
            detalle.setSubtotal(producto.getPrecio().multiply(BigDecimal.valueOf(linea.getValue())));
            pedido.getDetalles().add(detalle);
            total = total.add(detalle.getSubtotal());
        }
        pedido.setTotal(total);
        return pedido;
    }

    @Transactional
    public PedidoRespuesta editar(Long id, PedidoDto datos) {
        s.iniciar(CAJERO);
        pedidos.bloquear(id, ctx.empresaId()).orElseThrow(() -> new NoSuchElementException("Pedido no encontrado"));
        var pedido = obtener(id);
        if (pedido.getEstado() != Pedido.Estado.PENDIENTE
                || (pedido.getAnticipo() != null && pedido.getAnticipo().signum() > 0))
            throw new NegocioException("Solo se edita un pedido pendiente sin anticipos");
        var nuevo = preparar(datos);
        liberarReserva(pedido, "Edición de pedido #" + id);
        pedido.setNombreCliente(nuevo.getNombreCliente());
        pedido.setContacto(nuevo.getContacto());
        pedido.setModalidad(nuevo.getModalidad());
        pedido.setDireccionEntrega(nuevo.getDireccionEntrega());
        pedido.setFechaEntrega(nuevo.getFechaEntrega());
        pedido.setPersonalizacion(nuevo.getPersonalizacion());
        pedido.setSucursal(nuevo.getSucursal());
        pedido.setAlmacen(nuevo.getAlmacen());
        pedido.setTotal(nuevo.getTotal());
        pedido.getDetalles().clear();
        for (var detalle : nuevo.getDetalles()) {
            detalle.setPedido(pedido);
            pedido.getDetalles().add(detalle);
        }
        if (!Boolean.FALSE.equals(datos.reservarStock())) reservar(pedido);
        s.auditar("PEDIDOS", "EDITAR", id, "Pedido pendiente actualizado");
        return PedidoRespuesta.desde(pedidos.saveAndFlush(pedido));
    }

    @Transactional
    public void eliminar(Long id) {
        s.iniciar();
        pedidos.bloquear(id, ctx.empresaId()).orElseThrow(() -> new NoSuchElementException("Pedido no encontrado"));
        if (obtener(id).getEstado() != Pedido.Estado.CANCELADO) cambiarEstado(id, Pedido.Estado.CANCELADO);
    }

    void liberarParaVenta(Pedido p){liberarReserva(p,"Reserva aplicada a venta del pedido #"+p.getId());}
    private void liberarReserva(Pedido pedido, String motivo) {
        if (Boolean.FALSE.equals(pedido.getReservaActiva())) return;
        var cantidades = new TreeMap<Long,Integer>();
        for (var d : pedido.getDetalles()) cantidades.merge(d.getProducto().getId(), d.getCantidad(), Math::addExact);
        cantidades.forEach((producto, cantidad) -> s.devolverProducto(s.producto(producto), cantidad,
                pedido.getReservaReferencia(), motivo));
        pedido.setReservaActiva(false);
    }

    private void reservar(Pedido p) {
        String referencia = "PEDIDO:" + UUID.randomUUID();
        var almacen = existencias.almacen(p.getAlmacen() == null ? null : p.getAlmacen().getId(),
                p.getSucursal() == null ? null : p.getSucursal().getId());
        for (var detalle : p.getDetalles().stream().sorted(Comparator.comparing(d -> d.getProducto().getId())).toList()) {
            var producto = s.producto(detalle.getProducto().getId());
            if (!producto.isActivo()) throw new NegocioException("El producto " + producto.etiqueta() + " está inactivo");
            s.stockProducto(producto, almacen, -detalle.getCantidad(), null, MovimientoExistencia.Tipo.RESERVA,
                    "Reserva de pedido", referencia);
        }
        p.setAlmacen(almacen);
        p.setReservaReferencia(referencia);
        p.setReservaActiva(true);
    }

    @Transactional
    public PedidoRespuesta cambiarEstadoRespuesta(Long id, Pedido.Estado nuevo) {
        return PedidoRespuesta.desde(cambiarEstado(id, nuevo));
    }

    @Transactional
    public Pedido cambiarEstado(Long id, Pedido.Estado nuevo) {
        s.iniciar(CAJERO);
        pedidos.bloquear(id, ctx.empresaId()).orElseThrow(() -> new NoSuchElementException("Pedido no encontrado"));
        var pedido = obtener(id);
        boolean permitido = switch (pedido.getEstado()) {
            case PENDIENTE -> nuevo == Pedido.Estado.CONFIRMADO || nuevo == Pedido.Estado.CANCELADO;
            case CONFIRMADO -> nuevo == Pedido.Estado.EN_PREPARACION || nuevo == Pedido.Estado.CANCELADO;
            case EN_PREPARACION -> nuevo == Pedido.Estado.LISTO || nuevo == Pedido.Estado.CANCELADO;
            case LISTO -> nuevo == Pedido.Estado.ENTREGADO || nuevo == Pedido.Estado.CANCELADO;
            default -> false;
        };
        if (!permitido) throw new NegocioException("Transición inválida de " + pedido.getEstado() + " a " + nuevo);
        if (nuevo == Pedido.Estado.CANCELADO) {
            if(pedido.getVenta()!=null)throw new NegocioException("Pedido facturado: gestione la devolución de la venta");
            if (!ctx.admin()) throw new AccessDeniedException("Solo ADMIN puede cancelar pedidos");
            if (pedido.getAnticipo() != null && pedido.getAnticipo().signum() > 0)
                throw new NegocioException("Pedido con anticipo: requiere devolución antes de cancelar");
            liberarReserva(pedido, "Cancelación pedido #" + id);
        }
        if (nuevo == Pedido.Estado.LISTO && Boolean.FALSE.equals(pedido.getReservaActiva())) reservar(pedido);
        pedido.setEstado(nuevo);
        notificaciones.cambio(pedido,"Estado: "+nuevo);
        s.auditar("PEDIDOS", "ESTADO", id, nuevo.name());
        return pedido;
    }
}
