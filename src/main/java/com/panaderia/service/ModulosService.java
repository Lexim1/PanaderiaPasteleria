package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.ModuloEmpresaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/** Habilitación de módulos por empresa (RF-PL-03). Un módulo oculto conserva todo su historial. */
@Service @RequiredArgsConstructor
public class ModulosService {
    private final ModuloEmpresaRepository repo;

    /** Siempre se consulta la BD: la habilitación no se guarda en caché (RNF-08). */
    @Transactional(readOnly = true)
    public boolean habilitado(Long empresaId, Modulo m) {
        return m.isObligatorio() || !repo.existsByEmpresaIdAndModuloAndActivoFalse(empresaId, m);
    }

    @Transactional
    public void sembrar(Empresa e) {
        for (Modulo m : Modulo.values()) {
            var fila = new ModuloEmpresa();
            fila.setEmpresa(e);
            fila.setModulo(m);
            fila.setActivo(true);
            repo.save(fila);
        }
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listar(Long empresaId) {
        var deshabilitados = new HashSet<Modulo>();
        repo.findByEmpresaId(empresaId).stream().filter(f -> !f.isActivo()).forEach(f -> deshabilitados.add(f.getModulo()));
        var salida = new ArrayList<Map<String, Object>>();
        for (Modulo m : Modulo.values()) {
            var fila = new LinkedHashMap<String, Object>();
            fila.put("modulo", m);
            fila.put("habilitado", m.isObligatorio() || !deshabilitados.contains(m));
            fila.put("obligatorio", m.isObligatorio());
            fila.put("requiere", m.requiere());
            salida.add(fila);
        }
        return salida;
    }

    /** Aplica los cambios validando obligatorios y dependencias. Devuelve el detalle de lo modificado para la auditoría. */
    @Transactional
    public List<String> actualizar(Empresa e, Map<Modulo, Boolean> cambios) {
        var estado = new EnumMap<Modulo, Boolean>(Modulo.class);
        listar(e.getId()).forEach(f -> estado.put((Modulo) f.get("modulo"), (Boolean) f.get("habilitado")));
        var nuevo = new EnumMap<>(estado);
        cambios.forEach((m, v) -> {
            if (v == null) throw new IllegalArgumentException("Indique true o false para " + m);
            if (m.isObligatorio() && !v) throw new NegocioException("El módulo " + m + " es obligatorio y no puede deshabilitarse");
            nuevo.put(m, v);
        });
        for (Modulo m : Modulo.values()) {
            if (!nuevo.get(m)) continue;
            for (Modulo req : m.requiere())
                if (!nuevo.get(req)) throw new NegocioException("El módulo " + m + " requiere el módulo " + req + " habilitado");
        }
        var detalle = new ArrayList<String>();
        for (Modulo m : Modulo.values()) {
            if (nuevo.get(m).equals(estado.get(m))) continue;
            var fila = repo.findByEmpresaIdAndModulo(e.getId(), m).orElseGet(() -> {
                var f = new ModuloEmpresa();
                f.setEmpresa(e);
                f.setModulo(m);
                return f;
            });
            fila.setActivo(nuevo.get(m));
            repo.save(fila);
            detalle.add(m + (nuevo.get(m) ? " habilitado" : " deshabilitado"));
        }
        return detalle;
    }

    /** Módulo funcional al que pertenece una ruta de la aplicación, o null si la ruta no pertenece a un módulo opcional. */
    public static Modulo deRuta(String uri) {
        String resto;
        if (uri.startsWith("/api/gestion/")) resto = uri.substring("/api/gestion/".length());
        else if (uri.startsWith("/gestion/api/")) resto = uri.substring("/gestion/api/".length());
        else if (uri.startsWith("/api/")) resto = uri.substring("/api/".length());
        else resto = uri.startsWith("/") ? uri.substring(1) : uri;
        int corte = resto.indexOf('/');
        String segmento = corte < 0 ? resto : resto.substring(0, corte);
        return switch (segmento) {
            case "clientes" -> Modulo.CLIENTES;
            case "proveedores" -> Modulo.PROVEEDORES;
            case "compras" -> Modulo.COMPRAS;
            case "recetas" -> Modulo.RECETAS;
            case "produccion", "taller" -> Modulo.PRODUCCION;
            case "planificacion" -> Modulo.PLANIFICACION;
            case "ventas", "pos", "cuentas-cobrar", "devoluciones" -> Modulo.VENTAS;
            case "cajas", "gastos", "conciliacion" -> Modulo.CAJA;
            case "tributacion" -> Modulo.TRIBUTACION;
            case "series", "comprobantes", "notas-credito" -> Modulo.FACTURACION;
            case "mermas", "movimientos-producto", "inventario", "sobrantes" -> Modulo.INVENTARIO;
            case "jornadas" -> Modulo.PRODUCCION;
            case "reportes", "libro-mayor" -> Modulo.REPORTES;
            case "politicas", "configuracion", "categorias", "unidades" -> Modulo.CONFIGURACION;
            case "conversiones", "insumos" -> Modulo.INSUMOS;
            case "pedidos", "encargos", "notificaciones-pedidos" -> Modulo.PEDIDOS;
            case "productos", "catalogo", "catalogo-productos" -> Modulo.CATALOGO;
            case "usuarios", "accesos" -> Modulo.USUARIOS;
            case "promociones", "cupones" -> Modulo.DESCUENTOS;
            case "delivery" -> Modulo.DELIVERY;
            default -> null;
        };
    }
}
