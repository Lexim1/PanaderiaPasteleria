package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.domain.ConfiguracionOperativa.Tipo;
import com.panaderia.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Asistente de configuración inicial (RF-AL-06). Indica qué falta configurar y a dónde ir, sin bloquear el ingreso al panel
 * y sin pedir configuración de módulos que la empresa no tiene habilitados.
 */
@Service @RequiredArgsConstructor
public class AsistenteConfiguracionService {
    private final OperacionSoporte s;
    private final EmpresaContexto ctx;
    private final ModulosService modulos;
    private final ProductoRepository productos;
    private final InsumoRepository insumos;
    private final UsuarioRepository usuarios;

    @Transactional(readOnly = true)
    public Map<String, Object> pendientes() {
        s.permiso();
        Long empresa = ctx.empresaId();
        var config = s.listar(ConfiguracionOperativa.class).stream().filter(RegistroEmpresa::isActivo).toList();
        var items = new ArrayList<Map<String, Object>>();
        agregar(items, "sucursal", "Registrar la sucursal principal", cuenta(config, Tipo.SUCURSAL) > 0, "ventas, cajas y almacenes", "configuracion");
        agregar(items, "almacen", "Registrar el almacén principal", cuenta(config, Tipo.ALMACEN) > 0, "control de existencias por ubicación", "configuracion");
        agregar(items, "unidades", "Registrar las unidades de medida", cuenta(config, Tipo.UNIDAD) > 0, "insumos, recetas y compras", "configuracion");
        agregar(items, "categorias", "Registrar categorías de productos", cuenta(config, Tipo.CATEGORIA) > 0, "organizar el catálogo", "configuracion");
        agregar(items, "medios-pago", "Activar los medios de pago", cuenta(config, Tipo.MEDIO_PAGO) > 0, "registrar ventas y pagos", "configuracion");
        agregar(items, "productos", "Registrar productos con precio", productos.findByEmpresaId(empresa).stream().anyMatch(p -> p.isActivo() && p.getPrecio() != null && p.getPrecio().signum() > 0), "registrar ventas", "productos");
        if (modulos.habilitado(empresa, Modulo.INSUMOS))
            agregar(items, "insumos", "Registrar insumos", insumos.findByEmpresaId(empresa).stream().anyMatch(Insumo::isActivo), "recetas, compras y producción", "insumos");
        if (modulos.habilitado(empresa, Modulo.TRIBUTACION))
            agregar(items, "tributacion", "Configurar el impuesto vigente", s.listar(ConfiguracionTributaria.class).stream()
                    .anyMatch(t -> t.isActivo() && !t.getVigenteDesde().isAfter(LocalDateTime.now())), "calcular ventas", "tributacion");
        if (modulos.habilitado(empresa, Modulo.FACTURACION))
            agregar(items, "series", "Registrar series de comprobantes", s.listar(SerieComprobante.class).stream().anyMatch(RegistroEmpresa::isActivo), "emitir comprobantes", "series");
        if (modulos.habilitado(empresa, Modulo.PROVEEDORES))
            agregar(items, "proveedores", "Registrar proveedores", s.listar(Proveedor.class).stream().anyMatch(RegistroEmpresa::isActivo), "compras", "proveedores");
        agregar(items, "personal", "Registrar al personal y asignar roles", usuarios.findByEmpresaId(empresa).stream().filter(u -> u.getRol() != Usuario.Rol.ADMIN).anyMatch(Usuario::isActivo), "operar con cajeros, panaderos y otros roles", "usuarios");
        long completos = items.stream().filter(i -> (Boolean) i.get("completo")).count();
        var r = new LinkedHashMap<String, Object>();
        r.put("completados", completos);
        r.put("total", items.size());
        r.put("pendientes", items.stream().filter(i -> !(Boolean) i.get("completo")).toList());
        r.put("detalle", items);
        r.put("nota", "Puede usar el panel sin completar todo: cada operación indica qué configuración falta cuando la necesita.");
        return r;
    }

    private static long cuenta(List<ConfiguracionOperativa> config, Tipo tipo) {
        return config.stream().filter(c -> c.getTipo() == tipo).count();
    }

    private static void agregar(List<Map<String, Object>> items, String clave, String titulo, boolean completo, String necesarioPara, String modulo) {
        var m = new LinkedHashMap<String, Object>();
        m.put("clave", clave);
        m.put("titulo", titulo);
        m.put("completo", completo);
        m.put("necesarioPara", necesarioPara);
        // Productos e insumos tienen su propia pantalla; el resto se abre dentro de Gestión.
        m.put("accesoDirecto", modulo.equals("productos") || modulo.equals("insumos") ? "/" + modulo : "/gestion?modulo=" + modulo);
        items.add(m);
    }
}
