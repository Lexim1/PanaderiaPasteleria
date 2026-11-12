package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.function.Function;

/**
 * Exportación de datos de la empresa (RF-PL-06, RF-RP-07). Solo ADMIN: los usuarios operativos no pueden descargar
 * información completa. Cada descarga queda en la auditoría de la empresa y en la global.
 */
@Service @RequiredArgsConstructor
public class ExportacionService {
    public static final List<String> TIPOS = List.of("productos", "insumos", "clientes", "proveedores", "ventas", "compras", "pedidos", "produccion", "inventario", "existencias", "mermas");

    public record Resultado(String tipo, List<String> columnas, List<Map<String, Object>> filas) {}

    private final OperacionSoporte s;
    private final EmpresaContexto ctx;
    private final ProductoRepository productos;
    private final InsumoRepository insumos;
    private final PedidoRepository pedidos;
    private final AuditoriaGlobalService global;
    private final InventarioService inventario;

    @Transactional
    public Resultado exportar(String tipo, LocalDate desde, LocalDate hasta) {
        s.permiso();
        if (desde != null && hasta != null && hasta.isBefore(desde)) throw new IllegalArgumentException("Rango de fechas inválido");
        String t = tipo == null ? "" : tipo.trim().toLowerCase(Locale.ROOT);
        Long empresa = ctx.empresaId();
        List<Map<String, Object>> filas = switch (t) {
            case "productos" -> productos.findByEmpresaId(empresa).stream().map(p -> fila(
                    "id", p.getId(), "codigo", p.getCodigo(), "nombre", p.getNombre(), "categoria", p.getCategoria(), "tipo", p.getTipo(),
                    "unidadVenta", p.getUnidadVenta(), "precio", p.getPrecio(), "stock", p.getStock(), "vidaUtilDias", p.getVidaUtilDias(), "activo", p.isActivo())).toList();
            case "insumos" -> insumos.findByEmpresaId(empresa).stream().map(i -> fila(
                    "id", i.getId(), "codigo", i.getCodigo(), "nombre", i.getNombre(), "unidadMedida", i.getUnidadMedida(), "stockActual", i.getStockActual(),
                    "stockMinimo", i.getStockMinimo(), "costoUnitario", i.getCostoUnitario(), "activo", i.isActivo())).toList();
            case "clientes" -> registros(Cliente.class, desde, hasta, c -> fila("id", c.getId(), "nombre", c.getNombre(), "documento", c.getDocumento(),
                    "contacto", c.getContacto(), "direccion", c.getDireccion(), "activo", c.isActivo(), "creado", c.getCreado()));
            case "proveedores" -> registros(Proveedor.class, desde, hasta, p -> fila("id", p.getId(), "tipoDocumento", p.getTipoDocumento(), "documento", p.getDocumento(),
                    "nombre", p.getNombre(), "contacto", p.getContacto(), "direccion", p.getDireccion(), "condicionPago", p.getCondicionPago(), "activo", p.isActivo()));
            case "ventas" -> registros(Venta.class, desde, hasta, v -> fila("id", v.getId(), "fecha", v.getCreado(), "estado", v.getEstado(), "sucursal", v.getSucursal().getNombre(),
                    "cliente", v.getCliente() == null ? null : v.getCliente().getNombre(), "usuario", v.getUsuario(), "subtotal", v.getSubtotal(), "descuento", v.getDescuento(),
                    "baseImponible", v.getBaseImponible(), "impuesto", v.getImpuesto(), "total", v.getTotal(), "pagado", v.getPagado()));
            case "compras" -> registros(Compra.class, desde, hasta, c -> fila("id", c.getId(), "fecha", c.getCreado(), "estado", c.getEstado(), "proveedor", c.getProveedor().getNombre(),
                    "motivo", c.getMotivo(), "fechaEsperada", c.getFechaEsperada(), "total", c.getTotal(), "pagado", c.getPagado()));
            case "pedidos" -> pedidos.findByEmpresaIdOrderByFechaCreacionDesc(empresa).stream()
                    .filter(p -> enRango(p.getFechaCreacion(), desde, hasta))
                    .map(p -> fila("id", p.getId(), "fecha", p.getFechaCreacion(), "estado", p.getEstado(), "modalidad", p.getModalidad(), "cliente", p.getNombreCliente(),
                            "contacto", p.getContacto(), "fechaEntrega", p.getFechaEntrega(), "total", p.getTotal(), "anticipo", p.getAnticipo())).toList();
            case "produccion" -> registros(OrdenProduccion.class, desde, hasta, o -> fila("id", o.getId(), "fecha", o.getFecha(), "estado", o.getEstado(),
                    "producto", o.getReceta().getProducto().getNombre(), "versionReceta", o.getReceta().getNumeroVersion(), "cantidad", o.getCantidad(), "conforme", o.getConforme(),
                    "defectuosa", o.getDefectuosa(), "responsable", o.getResponsable()));
            case "inventario" -> registros(MovimientoProducto.class, desde, hasta, m -> fila("id", m.getId(), "fecha", m.getCreado(), "producto", m.getProducto().getNombre(),
                    "cantidad", m.getCantidad(), "stockAnterior", m.getStockAnterior(), "stockNuevo", m.getStockNuevo(), "motivo", m.getMotivo(), "usuario", m.getUsuario()));
            case "existencias" -> existencias();
            case "mermas" -> registros(Merma.class, desde, hasta, m -> fila("id", m.getId(), "fecha", m.getCreado(),
                    "articulo", m.getProducto() != null ? m.getProducto().getNombre() : m.getInsumo() != null ? m.getInsumo().getNombre() : null,
                    "cantidad", m.getCantidad(), "motivo", m.getMotivo(), "destino", m.getDestino(), "usuario", m.getUsuario()));
            default -> throw new IllegalArgumentException("Tipo de exportación no disponible. Valores permitidos: " + TIPOS);
        };
        List<String> columnas = filas.isEmpty() ? List.of() : new ArrayList<>(filas.get(0).keySet());
        var usuario = ctx.usuario();
        s.auditar("EXPORTACION", "EXPORTAR", null, "Exportó " + t + " (" + filas.size() + " registros)");
        global.registrar(usuario.getUsername(), "EXPORTACION", "EXPORTAR_" + t.toUpperCase(Locale.ROOT), usuario.getEmpresa(), filas.size() + " registros");
        return new Resultado(t, columnas, filas);
    }

    private List<Map<String,Object>> existencias() {
        var datos = inventario.consultar();
        var almacenes = datos.almacenes().stream().collect(java.util.stream.Collectors.toMap(InventarioService.Almacen::id, a -> a));
        return datos.existencias().stream().map(e -> {
            var a = almacenes.get(e.almacenId());
            return fila("codigo",e.articulo().codigo(),"articulo",e.articulo().nombre(),"tipo",e.articulo().tipo(),
                    "sucursal",a==null?null:a.sucursal(),"almacen",a==null?null:a.nombre(),"unidad",e.articulo().unidad(),
                    "existencia",e.cantidad(),"disponible",e.disponible(),"minimoGlobal",e.articulo().minimo(),
                    "lotes",e.lotes().stream().map(l->l.codigo()+" "+l.vencimiento()+" ("+l.cantidad()+")")
                            .collect(java.util.stream.Collectors.joining(", ")));
        }).toList();
    }

    private <T extends RegistroEmpresa> List<Map<String, Object>> registros(Class<T> tipo, LocalDate desde, LocalDate hasta, Function<T, Map<String, Object>> f) {
        return s.listar(tipo).stream().filter(r -> enRango(r.getCreado(), desde, hasta)).map(f).toList();
    }

    private static boolean enRango(LocalDateTime fecha, LocalDate desde, LocalDate hasta) {
        if (fecha == null) return true;
        return (desde == null || !fecha.toLocalDate().isBefore(desde)) && (hasta == null || !fecha.toLocalDate().isAfter(hasta));
    }

    private static Map<String, Object> fila(Object... paresClaveValor) {
        var m = new LinkedHashMap<String, Object>();
        for (int i = 0; i < paresClaveValor.length; i += 2) m.put((String) paresClaveValor[i], paresClaveValor[i + 1]);
        return m;
    }

    /** CSV compatible con Excel. Las celdas de texto que empiezan con = + - @ se neutralizan para evitar inyección de fórmulas. */
    public static String aCsv(Resultado r) {
        var sb = new StringBuilder("﻿");
        sb.append(String.join(";", r.columnas())).append("\r\n");
        for (var fila : r.filas()) {
            var celdas = new ArrayList<String>();
            for (String c : r.columnas()) celdas.add(celda(fila.get(c)));
            sb.append(String.join(";", celdas)).append("\r\n");
        }
        return sb.toString();
    }

    private static String celda(Object valor) {
        if (valor == null) return "";
        String texto = valor.toString();
        if (valor instanceof CharSequence && !texto.isEmpty() && "=+-@\t\r".indexOf(texto.charAt(0)) >= 0) texto = "'" + texto;
        if (texto.contains(";") || texto.contains("\"") || texto.contains("\n") || texto.contains("\r")) texto = "\"" + texto.replace("\"", "\"\"") + "\"";
        return texto;
    }
}
