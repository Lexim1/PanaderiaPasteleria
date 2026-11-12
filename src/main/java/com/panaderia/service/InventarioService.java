package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.*;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

import static com.panaderia.domain.MovimientoExistencia.Tipo.*;
import static com.panaderia.domain.Usuario.Rol.ALMACEN;
import static com.panaderia.domain.Usuario.Rol.COMPRADOR;
import static com.panaderia.service.ExistenciasService.Articulo;
import static com.panaderia.service.ExistenciasService.DatosLote;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class InventarioService {
    private final OperacionSoporte s;
    private final ExistenciaRepository saldos;
    private final LoteInventarioRepository lotes;
    private final MovimientoExistenciaRepository movimientos;

    public enum TipoArticulo { PRODUCTO, INSUMO }
    public enum Operacion { ENTRADA, SALIDA, CONTEO, MERMA }
    public record Almacen(Long id, String nombre, Long sucursalId, String sucursal) {}
    public record ArticuloVista(TipoArticulo tipo, Long id, String codigo, String nombre, String unidad,
                                BigDecimal total, BigDecimal minimo, boolean controlaLote) {}
    public record LoteVista(String codigo, LocalDate vencimiento, BigDecimal cantidad, boolean vencido) {}
    public record Saldo(ArticuloVista articulo, Long almacenId, BigDecimal cantidad, BigDecimal disponible,
                         List<LoteVista> lotes, boolean saldoPrevio) {}
    public record Movimiento(Long id, LocalDateTime fecha, String articulo, String almacen, String lote,
                             MovimientoExistencia.Tipo tipo, BigDecimal diferencia, BigDecimal saldo, String motivo, String usuario) {}
    public record Vista(List<Almacen> almacenes, List<ArticuloVista> articulos, List<Saldo> existencias) {}
    public record Ajuste(@NotNull TipoArticulo tipo, @NotNull Long articuloId, @NotNull Long almacenId,
                         @NotNull Operacion operacion, @NotNull @PositiveOrZero @Digits(integer=9,fraction=3) BigDecimal cantidad,
                         @Size(max=60) String lote, LocalDate vencimiento, @NotBlank @Size(max=210) String motivo) {}
    public record Traslado(@NotNull TipoArticulo tipo, @NotNull Long articuloId, @NotNull Long origenId,
                           @NotNull Long destinoId, @NotNull @DecimalMin("0.001") @Digits(integer=9,fraction=3) BigDecimal cantidad,
                           @Size(max=60) String lote, LocalDate vencimiento, @NotBlank @Size(max=210) String motivo) {}
    public record ControlLote(@NotNull TipoArticulo tipo, @NotNull Long articuloId, boolean habilitado) {}

    public Vista consultar() {
        s.permiso(ALMACEN, COMPRADOR);
        Long empresa = s.ctx.empresaId();
        var ubicaciones = s.existencias.almacenes().stream()
                .map(a -> new Almacen(a.getId(), a.getNombre(), a.getSucursal().getId(), a.getSucursal().getNombre())).toList();
        var productos = s.productos.findByEmpresaId(empresa).stream().filter(Producto::isActivo).map(this::vista).toList();
        var insumos = s.insumos.findByEmpresaId(empresa).stream().filter(Insumo::isActivo).map(this::vista).toList();
        var articulos = new ArrayList<>(productos);
        articulos.addAll(insumos);
        var porExistencia = lotes.findByEmpresaIdOrderByVencimientoAscIdAsc(empresa).stream()
                .filter(l -> l.getCantidad().signum() > 0).collect(Collectors.groupingBy(l -> l.getExistencia().getId()));
        var existencias = new ArrayList<Saldo>();
        var asignados = new HashSet<String>();
        var hoy = LocalDate.now();
        for (var fila : saldos.findByEmpresaId(empresa)) {
            var articulo = fila.getProducto() == null ? vista(fila.getInsumo()) : vista(fila.getProducto());
            asignados.add(articulo.tipo() + ":" + articulo.id());
            var susLotes = porExistencia.getOrDefault(fila.getId(), List.of()).stream().map(l ->
                    new LoteVista(l.getCodigo(), l.getVencimiento(), l.getCantidad(), l.getVencimiento().isBefore(hoy))).toList();
            var disponible = articulo.controlaLote() ? susLotes.stream().filter(l -> !l.vencido()).map(LoteVista::cantidad)
                    .reduce(BigDecimal.ZERO, BigDecimal::add) : fila.getCantidad();
            existencias.add(new Saldo(articulo, fila.getAlmacen().getId(), fila.getCantidad(), disponible, susLotes, false));
        }
        var principal = ubicaciones.isEmpty() ? null : ubicaciones.get(0).id();
        for (var a : articulos) {
            if (asignados.contains(a.tipo() + ":" + a.id())) continue;
            existencias.add(new Saldo(a, principal, a.total(), a.controlaLote() ? BigDecimal.ZERO : a.total(), List.of(), a.total().signum() > 0));
        }
        existencias.sort(Comparator.comparing(e -> e.articulo().nombre(), String.CASE_INSENSITIVE_ORDER));
        return new Vista(ubicaciones, articulos, existencias);
    }

    public List<Movimiento> historial(Long almacenId) {
        s.permiso(ALMACEN, COMPRADOR);
        var empresa = s.ctx.empresaId();
        var filas = almacenId == null ? movimientos.findTop200ByEmpresaIdOrderByIdDesc(empresa)
                : movimientos.findTop200ByEmpresaIdAndExistenciaAlmacenIdOrderByIdDesc(empresa, almacenId);
        return filas.stream().map(m -> {
            var e = m.getExistencia();
            return new Movimiento(m.getId(), m.getCreado(), e.getProducto() == null ? e.getInsumo().getNombre() : e.getProducto().etiqueta(),
                    e.getAlmacen().getNombre(), m.getLote() == null ? null : m.getLote().getCodigo(),
                    m.getTipo(), m.getDiferencia(), m.getSaldo(), m.getMotivo(), m.getUsuario());
        }).toList();
    }

    @Transactional
    public void ajustar(Ajuste d) {
        s.iniciar(ALMACEN);
        var articulo = articulo(d.tipo(), d.articuloId());
        var almacen = s.existencias.almacen(d.almacenId(), null);
        var lote = datosLote(d.lote(), d.vencimiento());
        var diferencia = switch (d.operacion()) {
            case ENTRADA -> d.cantidad();
            case SALIDA, MERMA -> d.cantidad().negate();
            case CONTEO -> d.cantidad().subtract(s.existencias.contado(articulo, almacen, lote));
        };
        if (d.operacion() != Operacion.CONTEO && d.cantidad().signum() == 0)
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero");
        var tipo = switch (d.operacion()) {
            case ENTRADA -> ENTRADA;
            case SALIDA -> SALIDA;
            case CONTEO -> AJUSTE;
            case MERMA -> MERMA;
        };
        var motivo = d.operacion() == Operacion.CONTEO ? "Conteo " + d.cantidad() + " · " + d.motivo() : d.motivo();
        mover(articulo, almacen, diferencia, lote, tipo, motivo, null);
        s.auditar("INVENTARIO", tipo.name(), articulo.id(), almacen.getNombre() + ": " + diferencia + " · " + motivo);
    }

    @Transactional
    public void transferir(Traslado d) {
        s.iniciar(ALMACEN);
        if (d.origenId().equals(d.destinoId())) throw new IllegalArgumentException("Los almacenes deben ser distintos");
        var articulo = articulo(d.tipo(), d.articuloId());
        var origen = s.existencias.almacen(d.origenId(), null);
        var destino = s.existencias.almacen(d.destinoId(), null);
        var lote = datosLote(d.lote(), d.vencimiento());
        if (articulo.porLote() && lote == null) throw new IllegalArgumentException("Seleccione el lote que se va a trasladar");
        String referencia = "TRASLADO:" + UUID.randomUUID();
        mover(articulo, origen, d.cantidad().negate(), lote, TRASLADO_SALIDA, d.motivo(), referencia);
        mover(articulo, destino, d.cantidad(), lote, TRASLADO_ENTRADA, d.motivo(), referencia);
        s.auditar("INVENTARIO","TRASLADAR",articulo.id(), origen.getNombre() + " → " + destino.getNombre() + ": " + d.cantidad());
    }

    @Transactional
    public void controlLote(ControlLote d) {
        s.iniciar();
        var articulo = articulo(d.tipo(), d.articuloId());
        if (articulo.porLote() == d.habilitado()) return;
        if (articulo.saldo().signum() != 0)
            throw new NegocioException("Registre un conteo o salida que deje el saldo en cero antes de cambiar el control por lote");
        if (articulo.producto() == null) articulo.insumo().setControlaLote(d.habilitado());
        else articulo.producto().setControlaLote(d.habilitado());
        s.auditar("INVENTARIO", "CONTROL_LOTE", articulo.id(), "Habilitado: " + d.habilitado());
    }

    private Articulo articulo(TipoArticulo tipo, Long id) {
        return tipo == TipoArticulo.PRODUCTO ? Articulo.de(s.producto(id)) : Articulo.de(s.insumo(id));
    }

    private void mover(Articulo articulo, ConfiguracionOperativa almacen, BigDecimal diferencia, DatosLote lote,
                       MovimientoExistencia.Tipo tipo, String motivo, String referencia) {
        if (articulo.producto() == null) {
            s.stockInsumo(articulo.insumo(), almacen, diferencia, lote, tipo, motivo, referencia);
        } else {
            int entero;
            try { entero = diferencia.intValueExact(); }
            catch (ArithmeticException e) { throw new IllegalArgumentException("Use cantidades enteras para productos"); }
            s.stockProducto(articulo.producto(), almacen, entero, lote, tipo, motivo, referencia);
        }
    }

    private static DatosLote datosLote(String codigo, LocalDate vencimiento) {
        return codigo == null && vencimiento == null ? null : new DatosLote(codigo, vencimiento);
    }

    private ArticuloVista vista(Producto p) {
        return new ArticuloVista(TipoArticulo.PRODUCTO, p.getId(), p.getCodigo(), p.etiqueta(), p.getUnidadVenta(),
                BigDecimal.valueOf(p.getStock()), p.getStockMinimo() == null ? null : BigDecimal.valueOf(p.getStockMinimo()), p.isControlaLote());
    }

    private ArticuloVista vista(Insumo i) {
        return new ArticuloVista(TipoArticulo.INSUMO, i.getId(), i.getCodigo(), i.getNombre(), i.getUnidadMedida(),
                Articulo.de(i).saldo(), i.getStockMinimo(), i.isControlaLote());
    }
}
