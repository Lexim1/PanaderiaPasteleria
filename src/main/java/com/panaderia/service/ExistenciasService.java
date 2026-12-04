package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

import static com.panaderia.domain.ConfiguracionOperativa.Tipo.ALMACEN;
import static com.panaderia.domain.MovimientoExistencia.Tipo.*;

/** Los movimientos se invocan dentro de una transacción que ya bloqueó la empresa y el artículo. */
@Service @RequiredArgsConstructor
public class ExistenciasService {
    private final EmpresaContexto ctx;
    private final OperacionRepository operaciones;
    private final ExistenciaRepository existencias;
    private final LoteInventarioRepository lotes;
    private final MovimientoExistenciaRepository movimientos;

    public record DatosLote(String codigo, LocalDate vencimiento) {}
    public record Articulo(Producto producto, Insumo insumo) {
        public static Articulo de(Producto p) { return new Articulo(p, null); }
        public static Articulo de(Insumo i) { return new Articulo(null, i); }
        public String nombre() { return producto == null ? insumo.getNombre() : producto.etiqueta(); }
        public Long id() { return producto == null ? insumo.getId() : producto.getId(); }
        public boolean porLote() { return producto == null ? insumo.isControlaLote() : producto.isControlaLote(); }
        public Empresa empresa() { return producto == null ? insumo.getEmpresa() : producto.getEmpresa(); }
        public BigDecimal saldo() { return producto == null ? Objects.requireNonNullElse(insumo.getStockActual(), BigDecimal.ZERO)
                : BigDecimal.valueOf(producto.getStock()); }
        public void saldo(BigDecimal saldo) {
            if (producto == null) insumo.setStockActual(saldo);
            else producto.setStock(saldo.intValueExact());
        }
    }

    public List<ConfiguracionOperativa> almacenes() {
        return operaciones.listar(ConfiguracionOperativa.class, ctx.empresaId()).stream()
                .filter(a -> a.getTipo() == ALMACEN && a.isActivo())
                .filter(a -> a.getSucursal() != null && a.getSucursal().isActivo())
                .sorted(Comparator.comparing(RegistroEmpresa::getId)).toList();
    }

    public void validarDesactivacion(ConfiguracionOperativa configuracion) {
        if (configuracion.getTipo() != ALMACEN && configuracion.getTipo() != ConfiguracionOperativa.Tipo.SUCURSAL) return;
        boolean contieneStock = existencias.findByEmpresaId(ctx.empresaId()).stream()
                .filter(e -> e.getCantidad().signum() > 0).map(ExistenciaAlmacen::getAlmacen)
                .anyMatch(a -> a.getId().equals(configuracion.getId())
                        || (a.getSucursal() != null && a.getSucursal().getId().equals(configuracion.getId())));
        if (contieneStock) throw new NegocioException("Traslade las existencias antes de desactivar esta ubicación");
    }

    public ConfiguracionOperativa almacen(Long id, Long sucursalId) {
        var opciones = almacenes().stream()
                .filter(a -> sucursalId == null || a.getSucursal().getId().equals(sucursalId)).toList();
        if (id != null) return opciones.stream().filter(a -> a.getId().equals(id)).findFirst()
                .orElseThrow(() -> new NegocioException("Seleccione un almacén activo de la sucursal y empresa"));
        if (opciones.isEmpty() && sucursalId != null && !almacenes().isEmpty())
            throw new NegocioException("Configure un almacén activo para esta sucursal");
        return opciones.isEmpty() ? null : opciones.get(0);
    }

    private List<ExistenciaAlmacen> saldos(Articulo a) {
        return a.producto() == null ? existencias.findByEmpresaIdAndInsumoId(ctx.empresaId(), a.id())
                : existencias.findByEmpresaIdAndProductoId(ctx.empresaId(), a.id());
    }

    public BigDecimal disponible(Articulo a, ConfiguracionOperativa almacen) {
        var filas = saldos(a);
        if (almacen == null) return filas.isEmpty() && !a.porLote() ? a.saldo() : BigDecimal.ZERO;
        if (filas.isEmpty()) {
            var principal = almacen(null, null);
            return !a.porLote() && principal != null && principal.getId().equals(almacen.getId()) ? a.saldo() : BigDecimal.ZERO;
        }
        return filas.stream().filter(e -> e.getAlmacen().getId().equals(almacen.getId())).findFirst()
                .map(e -> a.porLote() ? lotesVigentes(e).stream().map(LoteInventario::getCantidad)
                        .reduce(BigDecimal.ZERO, BigDecimal::add) : e.getCantidad()).orElse(BigDecimal.ZERO);
    }

    public Map<Long,BigDecimal> disponiblesProductos(List<Producto> productos, ConfiguracionOperativa almacen) {
        var empresa = ctx.empresaId();
        var existenciasProducto = existencias.findByEmpresaId(empresa).stream()
                .filter(e -> e.getProducto() != null).collect(Collectors.groupingBy(e -> e.getProducto().getId()));
        var hoy = LocalDate.now();
        var lotesVigentes = lotes.findByEmpresaIdOrderByVencimientoAscIdAsc(empresa).stream()
                .filter(l -> !l.getVencimiento().isBefore(hoy)).collect(Collectors.toMap(l -> l.getExistencia().getId(),
                        LoteInventario::getCantidad, BigDecimal::add));
        var principal = almacen(null, null);
        var resultado = new LinkedHashMap<Long,BigDecimal>();
        for (var p : productos) {
            if (!p.isActivo()) continue;
            var filas = existenciasProducto.getOrDefault(p.getId(), List.of());
            BigDecimal cantidad;
            if (filas.isEmpty()) {
                cantidad = !p.isControlaLote() && (principal == null || (almacen != null && principal.getId().equals(almacen.getId())))
                        ? BigDecimal.valueOf(p.getStock()) : BigDecimal.ZERO;
            } else {
                cantidad = filas.stream().filter(e -> almacen != null && e.getAlmacen().getId().equals(almacen.getId())).findFirst()
                        .map(e -> p.isControlaLote() ? lotesVigentes.getOrDefault(e.getId(), BigDecimal.ZERO) : e.getCantidad())
                        .orElse(BigDecimal.ZERO);
            }
            resultado.put(p.getId(), cantidad);
        }
        return resultado;
    }

    private List<LoteInventario> lotesVigentes(ExistenciaAlmacen e) {
        var hoy = LocalDate.now();
        boolean fefo=operaciones.listar(PoliticaNegocio.class,ctx.empresaId()).stream().findFirst().map(PoliticaNegocio::isFefo).orElse(true);
        return lotes.findByEmpresaIdAndExistenciaIdOrderByVencimientoAscIdAsc(ctx.empresaId(), e.getId()).stream()
                .filter(l -> l.getCantidad().signum() > 0 && !l.getVencimiento().isBefore(hoy))
                .sorted(fefo?Comparator.comparing(LoteInventario::getVencimiento).thenComparing(LoteInventario::getId):Comparator.comparing(LoteInventario::getCreado).thenComparing(LoteInventario::getId)).toList();
    }

    public void mover(Articulo articulo, ConfiguracionOperativa ubicacion, BigDecimal delta, DatosLote datosLote,
                      MovimientoExistencia.Tipo tipo, String motivo, String referencia) {
        validarDelta(articulo, delta);
        if (delta.signum() == 0 && tipo != AJUSTE) return;
        if (ubicacion == null) ubicacion = almacen(null, null);
        var filas = saldos(articulo);
        if (ubicacion == null) {
            if (articulo.porLote() || datosLote != null || !filas.isEmpty())
                throw new NegocioException("Configure un almacén activo para registrar el movimiento");
            articulo.saldo(validarSaldo(articulo, articulo.saldo().add(delta)));
            return;
        }
        var saldoFinal = validarSaldo(articulo, articulo.saldo().add(delta));
        var saldo = preparar(articulo, ubicacion, filas);
        if (!articulo.porLote()) {
            if (datosLote != null) throw new IllegalArgumentException("Este artículo no controla lotes");
            aplicar(saldo, null, delta, tipo, motivo, referencia);
        } else if (datosLote != null) {
            var lote = lote(saldo, datosLote, delta.signum() > 0);
            if (delta.signum() < 0 && lote.getVencimiento().isBefore(LocalDate.now())
                    && tipo != AJUSTE && tipo != MERMA)
                throw new NegocioException("El lote está vencido");
            aplicar(saldo, lote, delta, tipo, motivo, referencia);
        } else if (delta.signum() < 0) {
            var faltante = delta.negate();
            var candidatos = lotesVigentes(saldo);
            var disponible = candidatos.stream().map(LoteInventario::getCantidad).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (disponible.compareTo(faltante) < 0) throw new NegocioException("Stock vigente insuficiente para " + articulo.nombre());
            for (var lote : candidatos) {
                var cantidad = faltante.min(lote.getCantidad());
                aplicar(saldo, lote, cantidad.negate(), tipo, motivo, referencia);
                faltante = faltante.subtract(cantidad);
                if (faltante.signum() == 0) break;
            }
        } else throw new IllegalArgumentException("Indique lote y vencimiento para " + articulo.nombre());
        articulo.saldo(saldoFinal);
    }

    private ExistenciaAlmacen preparar(Articulo articulo, ConfiguracionOperativa ubicacion, List<ExistenciaAlmacen> filas) {
        if (filas.isEmpty() && articulo.saldo().signum() > 0) {
            if (articulo.porLote()) throw new NegocioException("El saldo anterior requiere asignación a lotes");
            var principal = almacen(null, null);
            var inicial = crear(articulo, principal);
            aplicar(inicial, null, articulo.saldo(), INICIAL, "Saldo previo incorporado al almacén principal", null);
            if (principal.getId().equals(ubicacion.getId())) return inicial;
        } else if (!filas.isEmpty()) {
            var total = filas.stream().map(ExistenciaAlmacen::getCantidad).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (total.compareTo(articulo.saldo()) != 0)
                throw new NegocioException("El saldo por almacén no coincide con el total de " + articulo.nombre());
        }
        return filas.stream().filter(e -> e.getAlmacen().getId().equals(ubicacion.getId())).findFirst()
                .orElseGet(() -> crear(articulo, ubicacion));
    }

    private ExistenciaAlmacen crear(Articulo articulo, ConfiguracionOperativa ubicacion) {
        var e = new ExistenciaAlmacen();
        e.setEmpresa(articulo.empresa());
        e.setAlmacen(ubicacion);
        e.setProducto(articulo.producto());
        e.setInsumo(articulo.insumo());
        return existencias.save(e);
    }

    private LoteInventario lote(ExistenciaAlmacen e, DatosLote datos, boolean crear) {
        if (datos.codigo() == null || datos.codigo().isBlank() || datos.codigo().length() > 60 || datos.vencimiento() == null)
            throw new IllegalArgumentException("Lote requiere código de hasta 60 caracteres y fecha de vencimiento");
        var existente = lotes.findByEmpresaIdAndExistenciaIdAndCodigoIgnoreCase(ctx.empresaId(), e.getId(), datos.codigo().trim());
        if (existente.isPresent()) {
            var l = existente.get();
            if (!l.getVencimiento().equals(datos.vencimiento()))
                throw new NegocioException("El lote ya tiene otra fecha de vencimiento en este almacén");
            return l;
        }
        if (!crear) throw new NoSuchElementException("Lote no encontrado");
        if (datos.vencimiento().isBefore(LocalDate.now())) throw new NegocioException("No se puede ingresar un lote vencido");
        var l = new LoteInventario();
        l.setEmpresa(e.getEmpresa());
        l.setExistencia(e);
        l.setCodigo(datos.codigo().trim());
        l.setVencimiento(datos.vencimiento());
        return lotes.save(l);
    }

    private void aplicar(ExistenciaAlmacen e, LoteInventario lote, BigDecimal delta, MovimientoExistencia.Tipo tipo,
                         String motivo, String referencia) {
        var saldo = e.getCantidad().add(delta);
        if (saldo.signum() < 0) throw new NegocioException("Stock insuficiente en " + e.getAlmacen().getNombre());
        if (lote != null) {
            var saldoLote = lote.getCantidad().add(delta);
            if (saldoLote.signum() < 0) throw new NegocioException("Stock insuficiente en lote " + lote.getCodigo());
            lote.setCantidad(saldoLote);
        }
        e.setCantidad(saldo);
        var m = new MovimientoExistencia();
        m.setEmpresa(e.getEmpresa());
        m.setExistencia(e);
        m.setLote(lote);
        m.setTipo(tipo);
        m.setDiferencia(delta);
        m.setSaldo(saldo);
        m.setMotivo(motivo.length() > 255 ? motivo.substring(0, 255) : motivo);
        m.setReferencia(referencia);
        m.setUsuario(ctx.usuario().getUsername());
        movimientos.save(m);
    }

    public List<MovimientoExistencia> movimientos(String referencia) {
        return movimientos.findByEmpresaIdAndReferenciaOrderByIdAsc(ctx.empresaId(), referencia);
    }

    public void devolver(Articulo articulo, BigDecimal cantidad, String referencia, String motivo) {
        var origen = (referencia == null ? List.<MovimientoExistencia>of() : movimientos(referencia)).stream()
                .filter(m -> m.getDiferencia().signum() < 0 && mismoArticulo(m.getExistencia(), articulo)).toList();
        if (origen.isEmpty()) {
            mover(articulo, null, cantidad, null, DEVOLUCION, motivo, null);
            return;
        }
        var total = origen.stream().map(m -> m.getDiferencia().negate()).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(cantidad) != 0) throw new NegocioException("No coincide la cantidad que se debe devolver a sus lotes");
        for (var m : origen)
            aplicar(m.getExistencia(), m.getLote(), m.getDiferencia().negate(), DEVOLUCION, motivo, referencia + ":REV");
        articulo.saldo(validarSaldo(articulo, articulo.saldo().add(cantidad)));
    }

    public void devolverParcial(Articulo articulo,int cantidad,int devueltaAntes,String referencia,String motivo){
        var origen=movimientos(referencia).stream().filter(m->m.getDiferencia().signum()<0&&mismoArticulo(m.getExistencia(),articulo)).toList();
        if(origen.isEmpty()){mover(articulo,null,BigDecimal.valueOf(cantidad),null,DEVOLUCION,motivo,referencia+":PARCIAL");return;}
        int omitir=devueltaAntes,faltante=cantidad;
        for(var m:origen){int consumida=m.getDiferencia().negate().intValueExact();int salto=Math.min(omitir,consumida);omitir-=salto;int recuperar=Math.min(faltante,consumida-salto);
            if(recuperar>0){aplicar(m.getExistencia(),m.getLote(),BigDecimal.valueOf(recuperar),DEVOLUCION,motivo,referencia+":PARCIAL");faltante-=recuperar;}if(faltante==0)break;}
        if(faltante>0)throw new NegocioException("La devolución supera las salidas originales");
        articulo.saldo(validarSaldo(articulo,articulo.saldo().add(BigDecimal.valueOf(cantidad))));
    }
    private static boolean mismoArticulo(ExistenciaAlmacen e, Articulo a) {
        return a.producto() == null ? e.getInsumo() != null && e.getInsumo().getId().equals(a.id())
                : e.getProducto() != null && e.getProducto().getId().equals(a.id());
    }

    private static void validarDelta(Articulo articulo, BigDecimal delta) {
        if (delta == null || delta.stripTrailingZeros().scale() > (articulo.producto() == null ? 3 : 0))
            throw new IllegalArgumentException(articulo.producto() == null ? "Use hasta tres decimales" : "Use cantidades enteras para productos");
    }

    private static BigDecimal validarSaldo(Articulo a, BigDecimal saldo) {
        if (saldo.signum() < 0) throw new NegocioException("Stock insuficiente: " + a.nombre());
        if (saldo.compareTo(BigDecimal.valueOf(a.producto() == null ? 99_999_999_999L : Integer.MAX_VALUE)) > 0)
            throw new IllegalArgumentException("El saldo excede el máximo permitido");
        return saldo;
    }

    public BigDecimal contado(Articulo articulo, ConfiguracionOperativa almacen, DatosLote datos) {
        var filas = saldos(articulo);
        if (datos == null) {
            if (articulo.porLote()) throw new IllegalArgumentException("Seleccione el lote a contar");
            return disponible(articulo, almacen);
        }
        return filas.stream().filter(e -> e.getAlmacen().getId().equals(almacen.getId())).findFirst()
                .flatMap(e -> lotes.findByEmpresaIdAndExistenciaIdAndCodigoIgnoreCase(ctx.empresaId(), e.getId(), datos.codigo()))
                .map(LoteInventario::getCantidad).orElse(BigDecimal.ZERO);
    }
}
