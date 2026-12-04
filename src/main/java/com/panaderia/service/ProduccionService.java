package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.PedidoRepository;
import com.panaderia.repository.UsuarioRepository;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.util.*;

import static com.panaderia.domain.Usuario.Rol.*;

@Service @RequiredArgsConstructor @Transactional
public class ProduccionService {
    private final OperacionSoporte s;
    private final UsuarioRepository usuarios;
    private final PedidoRepository pedidos;
    private final JornadaService jornadas;

    public record Asignacion(@NotNull Long trabajadorId, Long equipoId, Long almacenOrigenId, Long almacenDestinoId) {}
    public record DesdePedido(@NotNull Long recetaId, @NotNull Long trabajadorId, Long equipoId,
                             Long almacenOrigenId, Long almacenDestinoId) {}

    public Receta receta(Long id, RecetaEntrada datos) {
        s.iniciar(PRODUCCION);
        var producto = s.producto(datos.productoId());
        if (!producto.isActivo() || producto.getTipo() == Producto.Tipo.REVENTA)
            throw new NegocioException("La receta requiere un producto elaborado activo");
        if (datos.minutosHorneado() != null && datos.minutosHorneado() > datos.minutos())
            throw new IllegalArgumentException("El tiempo de horneado debe estar incluido en la duración total");
        if (id != null) {
            var anterior = s.bloquear(Receta.class, id);
            s.activo(anterior);
            if (!anterior.getProducto().getId().equals(producto.getId())) throw new NegocioException("Cree otra receta para otro producto");
            anterior.setActivo(false);
        }
        var anteriores = s.listar(Receta.class).stream().filter(r -> r.getProducto().getId().equals(producto.getId())).toList();
        if (id == null && anteriores.stream().anyMatch(Receta::isActivo))
            throw new NegocioException("Ya existe una receta activa. Edítela para crear la siguiente versión.");
        var receta = new Receta();
        receta.setProducto(producto);
        receta.setNombre(datos.nombre() == null || datos.nombre().isBlank() ? producto.etiqueta() : datos.nombre().trim());
        receta.setRendimiento(datos.rendimiento());
        receta.setNumeroVersion(anteriores.stream().mapToInt(Receta::getNumeroVersion).max().orElse(0) + 1);
        receta.setMinutos(datos.minutos());
        receta.setMinutosHorneado(datos.minutosHorneado());
        receta.setProcedimiento(datos.procedimiento());
        receta.setRecursos(datos.recursos());
        s.nuevo(receta);
        var ids = new HashSet<Long>();
        for (var item : datos.ingredientes()) {
            if (!ids.add(item.insumoId())) throw new IllegalArgumentException("Insumo duplicado en receta");
            var insumo = s.insumo(item.insumoId());
            if (!insumo.isActivo() || insumo.getUnidadMedida() == null || insumo.getUnidadMedida().isBlank())
                throw new NegocioException("Seleccione insumos activos con unidad de inventario");
            var ingrediente = new IngredienteReceta();
            ingrediente.setEmpresa(receta.getEmpresa());
            ingrediente.setReceta(receta);
            ingrediente.setInsumo(insumo);
            ingrediente.setCantidad(item.cantidad());
            receta.getIngredientes().add(ingrediente);
        }
        s.auditar("RECETAS", "VERSIONAR", receta.getId(), "Versión=" + receta.getNumeroVersion());
        return receta;
    }

    @Transactional(readOnly=true)
    public Map<String,Object> escalar(Long id, BigDecimal cantidad) {
        s.permiso(PRODUCCION, PANADERO);
        if (cantidad == null || cantidad.signum() <= 0) throw new IllegalArgumentException("Cantidad debe ser positiva");
        var receta = s.obtener(Receta.class, id);
        List<Map<String,Object>> items = new ArrayList<>();
        BigDecimal costo = BigDecimal.ZERO;
        for (var ingrediente : receta.getIngredientes()) {
            var insumo = ingrediente.getInsumo();
            var requerido = consumo(ingrediente.getCantidad(), cantidad, receta.getRendimiento());
            var costoLinea = requerido.multiply(Objects.requireNonNullElse(insumo.getCostoUnitario(), BigDecimal.ZERO));
            costo = costo.add(costoLinea);
            var stock = ExistenciasService.Articulo.de(insumo).saldo();
            items.add(Map.of("insumoId", insumo.getId(), "nombre", insumo.getNombre(), "unidad", insumo.getUnidadMedida(),
                    "cantidad", requerido, "stock", stock, "suficiente", stock.compareTo(requerido) >= 0,
                    "costo", OperacionSoporte.dinero(costoLinea)));
        }
        return Map.of("recetaId", id, "version", receta.getNumeroVersion(), "cantidad", cantidad, "ingredientes", items,
                "costoEstimado", OperacionSoporte.dinero(costo));
    }

    static BigDecimal consumo(BigDecimal ingrediente, BigDecimal cantidad, BigDecimal rendimiento) {
        return ingrediente.multiply(cantidad).divide(rendimiento, 3, RoundingMode.CEILING);
    }

    public OrdenProduccion crear(ProduccionEntrada datos) {
        s.iniciar(PRODUCCION);
        var receta = recetaVigente(datos.recetaId());
        var orden = new OrdenProduccion();
        orden.setReceta(receta);
        orden.setCantidad(datos.cantidad());
        orden.setFecha(datos.fecha());
        orden.setResponsable(datos.responsable());
        orden.setRecurso(datos.recurso());
        configurar(orden, datos.trabajadorId(), datos.equipoId(), datos.almacenOrigenId(), datos.almacenDestinoId(), null);
        jornadas.abierta(orden.getFecha(),orden.getSucursal()==null?null:orden.getSucursal().getId());
        if (orden.getResponsable() == null || orden.getResponsable().isBlank()) throw new IllegalArgumentException("Indique el responsable de la orden");
        s.nuevo(orden);
        s.auditar("PRODUCCION", "CREAR", orden.getId(), "Orden manual; cantidad=" + datos.cantidad());
        return orden;
    }

    public OrdenProduccion desdePedido(Long id, DesdePedido datos) {
        s.iniciar(PRODUCCION);
        var pedido = pedidos.buscarDetalle(id, s.ctx.empresaId()).orElseThrow(() -> new NoSuchElementException("Pedido no encontrado"));
        if (pedido.getEstado() != Pedido.Estado.CONFIRMADO && pedido.getEstado() != Pedido.Estado.EN_PREPARACION)
            throw new NegocioException("Seleccione un pedido confirmado pendiente");
        if (!Boolean.FALSE.equals(pedido.getReservaActiva())) throw new NegocioException("El pedido ya tiene existencias reservadas");
        var receta = recetaVigente(datos.recetaId());
        var productoId = receta.getProducto().getId();
        int cantidad = pedido.getDetalles().stream().filter(d -> d.getProducto().getId().equals(productoId)).mapToInt(DetallePedido::getCantidad).sum();
        if (cantidad == 0) throw new IllegalArgumentException("El producto de la receta no pertenece al pedido");
        if (s.listar(OrdenProduccion.class).stream().anyMatch(o -> id.equals(o.getPedidoId())
                && o.getEstado() != OrdenProduccion.Estado.CANCELADA && productoId.equals(o.getReceta().getProducto().getId())))
            throw new NegocioException("Ya existe una orden vigente para este producto del pedido");
        var orden = new OrdenProduccion();
        orden.setPedido(pedido);
        orden.setReceta(receta);
        orden.setCantidad(cantidad);
        orden.setFecha(pedido.getFechaEntrega() == null ? LocalDate.now() : pedido.getFechaEntrega().toLocalDate());
        Long sucursalId = pedido.getSucursal() == null ? null : pedido.getSucursal().getId();
        configurar(orden, datos.trabajadorId(), datos.equipoId(), datos.almacenOrigenId(), datos.almacenDestinoId(), sucursalId);
        jornadas.abierta(orden.getFecha(),orden.getSucursal()==null?null:orden.getSucursal().getId());
        s.nuevo(orden);
        s.auditar("PRODUCCION", "GENERAR_DESDE_PEDIDO", orden.getId(), "Pedido #" + id);
        return orden;
    }

    private Receta recetaVigente(Long id) {
        var receta = s.obtener(Receta.class, id);
        s.activo(receta);
        if (!receta.getProducto().isActivo()) throw new NegocioException("Producto inactivo");
        return receta;
    }

    public OrdenProduccion asignar(Long id, Asignacion d) {
        s.iniciar(PRODUCCION);
        var orden = s.bloquear(OrdenProduccion.class, id);
        if (orden.getEstado() != OrdenProduccion.Estado.PENDIENTE || orden.getPlanId() != null)
            throw new NegocioException("Solo se pueden reasignar órdenes pendientes fuera de un plan aprobado");
        configurar(orden, d.trabajadorId(), d.equipoId(), d.almacenOrigenId(), d.almacenDestinoId(),
                orden.getSucursal() == null ? null : orden.getSucursal().getId());
        s.auditar("PRODUCCION", "ASIGNAR", id, orden.getResponsable());
        return orden;
    }

    private void configurar(OrdenProduccion orden, Long trabajadorId, Long equipoId,
                            Long origenId, Long destinoId, Long sucursalId) {
        var origen = s.existencias.almacen(origenId, sucursalId);
        if (origen != null) sucursalId = origen.getSucursal().getId();
        var destino = destinoId == null ? origen : s.existencias.almacen(destinoId, sucursalId);
        if (origen == null && destino != null) sucursalId = destino.getSucursal().getId();
        orden.setAlmacenOrigen(origen);
        orden.setAlmacenDestino(destino);
        orden.setSucursal(sucursalId == null ? null : s.configuracion(sucursalId, ConfiguracionOperativa.Tipo.SUCURSAL));
        if (equipoId != null) {
            var equipo = s.configuracion(equipoId, ConfiguracionOperativa.Tipo.RECURSO);
            if (sucursalId == null || equipo.getSucursal() == null || !equipo.getSucursal().getId().equals(sucursalId))
                throw new NegocioException("El recurso debe pertenecer a la sucursal de producción");
            orden.setEquipo(equipo);
            orden.setRecurso(equipo.getNombre());
        }
        if (trabajadorId != null) {
            var trabajador = trabajador(trabajadorId);
            orden.setTrabajador(trabajador);
            orden.setResponsable(trabajador.getUsername());
        }
    }

    Usuario trabajador(Long id) {
        return usuarios.findById(id).filter(u -> u.getEmpresa() != null && u.getEmpresa().getId().equals(s.ctx.empresaId())
                        && u.isActivo() && (u.getRol() == PANADERO || u.getRol() == PRODUCCION))
                .orElseThrow(() -> new NoSuchElementException("Trabajador de producción no disponible"));
    }

    OrdenProduccion desdePlan(DetallePlanProduccion linea) {
        var plan = linea.getPlan();
        var orden = new OrdenProduccion();
        orden.setLineaPlan(linea);
        orden.setReceta(linea.getReceta());
        orden.setCantidad(linea.getCantidad());
        orden.setFecha(plan.getFecha());
        orden.setSucursal(plan.getSucursal());
        orden.setAlmacenOrigen(plan.getAlmacenOrigen());
        orden.setAlmacenDestino(plan.getAlmacenDestino());
        orden.setTrabajador(linea.getTrabajador());
        orden.setResponsable(linea.getResponsable());
        orden.setEquipo(linea.getEquipo());
        orden.setRecurso(linea.getEquipo().getNombre());
        s.nuevo(orden);
        s.auditar("PRODUCCION", "GENERAR_DESDE_PLAN", orden.getId(), "Plan #" + plan.getId());
        return orden;
    }

    static boolean visible(OrdenProduccion orden, Usuario usuario) {
        if (usuario.getRol() != PANADERO) return true;
        return orden.getTrabajadorId() == null ? usuario.getUsername().equalsIgnoreCase(orden.getResponsable())
                : usuario.getId().equals(orden.getTrabajadorId());
    }

    public void validarAcceso(OrdenProduccion orden) {
        if (!visible(orden, s.ctx.usuario())) throw new NoSuchElementException("Orden no encontrada");
    }

    @Transactional(readOnly=true)
    public List<OrdenProduccion> ordenes() {
        s.permiso(PRODUCCION, PANADERO);
        var usuario = s.ctx.usuario();
        return s.listar(OrdenProduccion.class).stream().filter(o -> visible(o, usuario)).toList();
    }

    @Transactional(readOnly=true)
    public List<AvanceProduccion> avances(Long id) {
        s.permiso(PRODUCCION, PANADERO);
        validarAcceso(s.obtener(OrdenProduccion.class, id));
        return s.listar(AvanceProduccion.class).stream().filter(a -> a.getOrden().getId().equals(id)).toList();
    }

    public OrdenProduccion estado(Long id, EstadoProduccion datos) {
        s.iniciar(PRODUCCION, PANADERO);
        var orden = s.bloquear(OrdenProduccion.class, id);
        validarAcceso(orden);
        var anterior = orden.getEstado();
        var nuevo = datos.estado();
        boolean permitido = switch (anterior) {
            case PENDIENTE -> nuevo == OrdenProduccion.Estado.EN_PROCESO || nuevo == OrdenProduccion.Estado.CANCELADA;
            case EN_PROCESO -> nuevo == OrdenProduccion.Estado.PAUSADA || nuevo == OrdenProduccion.Estado.INCIDENCIA;
            case PAUSADA, INCIDENCIA -> nuevo == OrdenProduccion.Estado.EN_PROCESO;
            default -> false;
        };
        if (!permitido) throw new NegocioException("Transición inválida. Use finalizar para registrar el resultado.");
        if (anterior == OrdenProduccion.Estado.PENDIENTE && nuevo == OrdenProduccion.Estado.EN_PROCESO) consumir(orden);
        registrarAvance(orden, nuevo, datos.observaciones());
        return orden;
    }

    private void consumir(OrdenProduccion orden) {
        var receta = orden.getReceta();
        if (!receta.getProducto().isActivo()) throw new NegocioException("Producto inactivo");
        var origen = resolverAlmacen(orden.getAlmacenOrigen(), orden.getSucursal());
        orden.setAlmacenOrigen(origen);
        if (orden.getSucursal() == null && origen != null) orden.setSucursal(origen.getSucursal());
        for (var ingrediente : receta.getIngredientes().stream().sorted(Comparator.comparing(x -> x.getInsumo().getId())).toList()) {
            var insumo = s.insumo(ingrediente.getInsumo().getId());
            if (!insumo.isActivo()) throw new NegocioException("Insumo inactivo: " + insumo.getNombre());
            var cantidad = consumo(ingrediente.getCantidad(), BigDecimal.valueOf(orden.getCantidad()), receta.getRendimiento());
            var referencia = "ORDEN:" + orden.getId() + ":INSUMO:" + insumo.getId();
            s.stockInsumo(insumo, origen, cantidad.negate(), null, MovimientoExistencia.Tipo.CONSUMO,
                    "Consumo producción #" + orden.getId(), referencia);
            var movimientos = s.existencias.movimientos(referencia);
            if (movimientos.isEmpty()) guardarConsumo(orden, insumo, cantidad, null);
            else movimientos.forEach(m -> guardarConsumo(orden, insumo, m.getDiferencia().abs(), m.getLote()));
        }
    }

    private void guardarConsumo(OrdenProduccion orden, Insumo insumo, BigDecimal cantidad, LoteInventario lote) {
        var consumo = new ConsumoProduccion();
        consumo.setEmpresa(orden.getEmpresa());
        consumo.setOrden(orden);
        consumo.setInsumo(insumo);
        consumo.setCantidad(cantidad);
        consumo.setLote(lote);
        orden.getConsumos().add(consumo);
    }

    private ConfiguracionOperativa resolverAlmacen(ConfiguracionOperativa almacen, ConfiguracionOperativa sucursal) {
        return s.existencias.almacen(almacen == null ? null : almacen.getId(), sucursal == null ? null : sucursal.getId());
    }

    public OrdenProduccion finalizar(Long id, ResultadoProduccion datos) {
        s.iniciar(PRODUCCION, PANADERO);
        var orden = s.bloquear(OrdenProduccion.class, id);
        jornadas.abierta(orden.getFecha(),orden.getSucursal()==null?null:orden.getSucursal().getId());
        validarAcceso(orden);
        if (orden.getEstado() != OrdenProduccion.Estado.EN_PROCESO) throw new NegocioException("La orden debe estar en proceso");
        if ((long)datos.conforme() + datos.defectuosa() != orden.getCantidad())
            throw new IllegalArgumentException("Conforme + defectuosa debe igualar la cantidad ordenada");
        var producto = s.producto(orden.getReceta().getProducto().getId());
        var destino = resolverAlmacen(orden.getAlmacenDestino(), orden.getSucursal());
        orden.setAlmacenDestino(destino);
        if (datos.conforme() > 0) {
            ExistenciasService.DatosLote lote = null;
            if (producto.isControlaLote()) {
                if (producto.getVidaUtilDias() == null || producto.getVidaUtilDias() <= 0)
                    throw new NegocioException("Configure la vida útil del producto antes de finalizar");
                lote = new ExistenciasService.DatosLote("PROD-" + id, LocalDate.now().plusDays(producto.getVidaUtilDias()));
            }
            s.stockProducto(producto, destino, datos.conforme(), lote, MovimientoExistencia.Tipo.ENTRADA,
                    "Producción conforme #" + id, "PRODUCCION:" + id);
        }
        if (datos.defectuosa() > 0) {
            var merma = new Merma();
            merma.setProducto(producto);
            merma.setOrden(orden);
            merma.setCantidad(BigDecimal.valueOf(datos.defectuosa()));
            merma.setMotivo("Unidades defectuosas de producción #" + id);
            merma.setDestino("DESCARTE_EN_PRODUCCION");
            merma.setUsuario(s.ctx.usuario().getUsername());
            s.nuevo(merma);
        }
        orden.setConforme(datos.conforme());
        orden.setDefectuosa(datos.defectuosa());
        orden.setFinalizada(LocalDateTime.now());
        registrarAvance(orden, OrdenProduccion.Estado.FINALIZADA, datos.observaciones());
        return orden;
    }

    private void registrarAvance(OrdenProduccion orden, OrdenProduccion.Estado nuevo, String observaciones) {
        var avance = new AvanceProduccion();
        avance.setOrden(orden);
        avance.setAnterior(orden.getEstado());
        avance.setEstado(nuevo);
        avance.setUsuario(s.ctx.usuario().getUsername());
        avance.setObservaciones(observaciones);
        s.nuevo(avance);
        orden.setEstado(nuevo);
        orden.setObservaciones(observaciones);
        s.auditar("PRODUCCION", "ESTADO", orden.getId(), avance.getAnterior() + " → " + nuevo);
    }

    public Merma merma(MermaEntrada datos) {
        s.iniciar(ALMACEN, PRODUCCION);
        if ((datos.productoId() == null) == (datos.insumoId() == null))
            throw new IllegalArgumentException("Indique exactamente un producto o un insumo");
        var merma = new Merma();
        merma.setCantidad(datos.cantidad());
        merma.setMotivo(datos.motivo());
        merma.setDestino(datos.destino());
        merma.setUsuario(s.ctx.usuario().getUsername());
        if (datos.productoId() != null) {
            int cantidad;
            try { cantidad = datos.cantidad().intValueExact(); }
            catch (ArithmeticException e) { throw new IllegalArgumentException("Los productos requieren cantidades enteras"); }
            var p = s.producto(datos.productoId());
            s.stockProducto(p, null, -cantidad, null, MovimientoExistencia.Tipo.MERMA, "Merma: " + datos.motivo(), null);
            merma.setProducto(p);
        } else {
            var i = s.insumo(datos.insumoId());
            s.stockInsumo(i, null, datos.cantidad().negate(), null, MovimientoExistencia.Tipo.MERMA, "Merma: " + datos.motivo(), null);
            merma.setInsumo(i);
        }
        s.nuevo(merma);
        s.auditar("MERMAS", "REGISTRAR", merma.getId(), datos.motivo());
        return merma;
    }

    public Producto ajustar(Long id, StockEntrada datos) {
        s.iniciar(ALMACEN);
        var producto = s.producto(id);
        s.stockProducto(producto, null, Math.subtractExact(datos.stock(), producto.getStock()), null,
                MovimientoExistencia.Tipo.AJUSTE, "Inventario físico: " + datos.motivo(), null);
        s.auditar("INVENTARIO", "AJUSTAR_PRODUCTO", id, datos.motivo());
        return producto;
    }
}
