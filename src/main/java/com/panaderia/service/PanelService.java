package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.repository.VentaRepository;
import com.panaderia.repository.PedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.panaderia.domain.Usuario.Rol.*;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class PanelService {
    private final OperacionSoporte s;
    private final ModulosService modulos;
    private final VentaRepository ventas;
    private final PermisosService permisos;
    private final PedidoRepository pedidos;

    public record Enlace(String titulo, String ruta, Modulo modulo) {}
    public record Grupo(String titulo, List<Enlace> enlaces) {}
    public record Navegacion(String empresa, String usuario, String perfil, Usuario.Rol rol, List<Grupo> grupos) {}
    public record Indicador(String nombre, String valor, String detalle) {}
    public record Punto(String fecha, long ventas, BigDecimal ingresos, int alturaVentas, int alturaIngresos) {}
    public record Alerta(String articulo, String actual, String minimo) {}
    public record Resumen(List<Indicador> indicadores, List<Punto> actividad, List<Alerta> alertas) {}

    public Navegacion navegacion() {
        var usuario = s.ctx.usuario();
        var rol = usuario.getRol();
        String perfil = switch (rol) {
            case ADMIN -> "Administrador";
            case CAJERO -> "Cajero";
            case PANADERO -> "Panadero";
            case PRODUCCION -> "Encargado de producción";
            case ALMACEN -> "Almacén";
            case COMPRADOR -> "Compras";
            case REPARTIDOR -> "Repartidor";
            default -> rol.name();
        };
        var grupos = new ArrayList<Grupo>();
        grupos.add(new Grupo("Inicio", List.of(new Enlace("Panel", "/dashboard", null))));
        if (rol == ADMIN || rol == CAJERO) agregar(grupos, "Ventas",
                new Enlace("Punto de venta", "/pos", Modulo.VENTAS),
                gestion("Caja", "cajas", Modulo.CAJA), gestion("Clientes", "clientes", Modulo.CLIENTES),
                new Enlace("Pedidos", "/pedidos", Modulo.PEDIDOS), gestion("Encargos y anticipos", "encargos", Modulo.PEDIDOS),
                gestion("Comprobantes locales", "comprobantes", Modulo.FACTURACION));
        if(rol==ADMIN||rol==CAJERO)agregar(grupos,"Seguimiento comercial",
                new Enlace("Cuenta corriente","/cuentas-cobrar",Modulo.VENTAS),new Enlace("Devoluciones","/devoluciones",Modulo.VENTAS),
                new Enlace("Avisos de pedidos","/notificaciones-pedidos",Modulo.PEDIDOS));
        if(rol==ADMIN||rol==CAJERO||rol==REPARTIDOR)agregar(grupos,"Reparto",new Enlace("Despacho y entregas","/delivery",Modulo.DELIVERY));
        if (rol == ADMIN || rol == ALMACEN || rol == COMPRADOR) agregar(grupos, "Abastecimiento",
                new Enlace("Existencias y almacenes", "/inventario", Modulo.INVENTARIO),
                new Enlace("Insumos", "/insumos", Modulo.INSUMOS), gestion("Proveedores", "proveedores", Modulo.PROVEEDORES),
                gestion("Compras", "compras", Modulo.COMPRAS), gestion("Conversiones", "conversiones", Modulo.INSUMOS));
        if (rol == ADMIN || rol == PANADERO || rol == PRODUCCION) agregar(grupos, "Producción",
                new Enlace("Taller y órdenes", "/taller", Modulo.PRODUCCION),
                gestion("Recetas", "recetas", Modulo.RECETAS));
        if (rol == ADMIN || rol == PRODUCCION || rol == ALMACEN) agregar(grupos, "Control de mermas", gestion("Mermas", "mermas", Modulo.INVENTARIO));
        if(rol==ADMIN||rol==PRODUCCION)agregar(grupos,"Cierre de producción",new Enlace("Sobrantes y reaprovechamiento","/sobrantes",Modulo.INVENTARIO),new Enlace("Jornadas","/jornadas",Modulo.PRODUCCION));
        if (rol != REPARTIDOR) agregar(grupos, "Catálogo", new Enlace("Productos", "/catalogo", Modulo.CATALOGO));
        if (rol == ADMIN) agregar(grupos, "Administración",
                new Enlace("Promociones y cupones","/promociones",Modulo.DESCUENTOS),new Enlace("Gastos","/gastos",Modulo.CAJA),
                new Enlace("Conciliación digital","/conciliacion",Modulo.CAJA),new Enlace("Libro gerencial","/libro-mayor",Modulo.REPORTES),
                new Enlace("Políticas del negocio","/politicas",Modulo.CONFIGURACION),
                gestion("Categorías de producto", "categorias", Modulo.CONFIGURACION), gestion("Unidades de medida", "unidades", Modulo.CONFIGURACION), gestion("Configuración", "configuracion", Modulo.CONFIGURACION), gestion("Personal y permisos", "usuarios", Modulo.USUARIOS),
                gestion("Impuestos", "tributacion", Modulo.TRIBUTACION), gestion("Series locales", "series", Modulo.FACTURACION),
                new Enlace("Reportes y exportaciones", "/reportes/exportacion", Modulo.REPORTES),
                gestion("Auditoría", "auditoria", Modulo.AUDITORIA), gestion("Empresa", "empresa", Modulo.CONFIGURACION));
        var empresa = usuario.getEmpresa();
        String nombre = empresa.getNombreComercial();
        return new Navegacion(nombre == null || nombre.isBlank() ? empresa.getRazonSocial() : nombre,
                usuario.getUsername(), perfil, rol, grupos);
    }

    private static Enlace gestion(String titulo, String clave, Modulo modulo) {
        return new Enlace(titulo, "/gestion?modulo=" + clave, modulo);
    }

    private void agregar(List<Grupo> grupos, String titulo, Enlace... enlaces) {
        var disponibles = Arrays.stream(enlaces).filter(e -> habilitado(e.modulo())).toList();
        if (!disponibles.isEmpty()) grupos.add(new Grupo(titulo, disponibles));
    }

    private boolean habilitado(Modulo modulo) {
        return modulos.habilitado(s.ctx.empresaId(), modulo) && permisos.permite(s.ctx.usuario(), modulo, false);
    }

    public Resumen resumen() {
        var usuario = s.ctx.usuario();
        var rol = usuario.getRol();
        var hoy = LocalDate.now();
        var indicadores = new ArrayList<Indicador>();
        var puntos = new ArrayList<Punto>();
        var alertas = new ArrayList<Alerta>();
        if ((rol == ADMIN || rol == CAJERO) && habilitado(Modulo.VENTAS)) {
            var dias = ventas.actividad(s.ctx.empresaId(), rol == CAJERO ? usuario.getUsername() : null,
                    hoy.minusDays(6).atStartOfDay(), hoy.plusDays(1).atStartOfDay());
            var porDia = dias.stream().collect(Collectors.toMap(VentaRepository.Dia::getFecha, Function.identity()));
            long maxVentas = dias.stream().mapToLong(VentaRepository.Dia::getOperaciones).max().orElse(1);
            var maxIngresos = dias.stream().map(VentaRepository.Dia::getIngresos).max(BigDecimal::compareTo).orElse(BigDecimal.ONE);
            var formato = DateTimeFormatter.ofPattern("dd/MM");
            for (int i = 6; i >= 0; i--) {
                var fecha = hoy.minusDays(i);
                var fila = porDia.get(fecha);
                long cantidad = fila == null ? 0 : fila.getOperaciones();
                BigDecimal ingreso = fila == null ? BigDecimal.ZERO : fila.getIngresos();
                puntos.add(new Punto(formato.format(fecha), cantidad, ingreso,
                        porcentaje(BigDecimal.valueOf(cantidad), BigDecimal.valueOf(maxVentas)), porcentaje(ingreso, maxIngresos)));
            }
            var ultimo = puntos.get(puntos.size() - 1);
            indicadores.add(new Indicador("Ventas de hoy", String.valueOf(ultimo.ventas()), "Confirmadas"));
            indicadores.add(new Indicador("Ventas brutas de hoy", "S/ " + ultimo.ingresos().setScale(2, RoundingMode.HALF_UP), "Antes de devoluciones; incluye crédito"));
            var porCobrar=s.listar(Venta.class).stream().filter(v->v.isCredito()&&v.getEstado()==Venta.Estado.CONFIRMADA)
                    .filter(v->rol==ADMIN||v.getUsuario().equals(usuario.getUsername())).map(CobrosService::saldo).reduce(BigDecimal.ZERO,BigDecimal::add);
            indicadores.add(new Indicador("Por cobrar","S/ "+porCobrar.setScale(2,RoundingMode.HALF_UP),"Saldo pendiente de ventas al crédito"));
        }
        if ((rol == ADMIN || rol == ALMACEN) && habilitado(Modulo.INVENTARIO)) {
            s.productos.findByEmpresaId(s.ctx.empresaId()).stream()
                    .filter(p -> p.isActivo() && p.getStockMinimo() != null && p.getStock() <= p.getStockMinimo())
                    .forEach(p -> alertas.add(new Alerta(p.etiqueta(), String.valueOf(p.getStock()), String.valueOf(p.getStockMinimo()))));
            if (habilitado(Modulo.INSUMOS)) s.insumos.findByEmpresaId(s.ctx.empresaId()).stream()
                    .filter(i -> i.isActivo() && i.getStockMinimo() != null && i.getStockActual() != null
                            && i.getStockActual().compareTo(i.getStockMinimo()) <= 0)
                    .forEach(i -> alertas.add(new Alerta(i.getNombre(), i.getStockActual().stripTrailingZeros().toPlainString(),
                            i.getStockMinimo().stripTrailingZeros().toPlainString())));
            indicadores.add(new Indicador("Bajo stock", String.valueOf(alertas.size()), "Artículos en el mínimo o por debajo"));
        }
        if ((rol == ADMIN || rol == PANADERO || rol == PRODUCCION) && habilitado(Modulo.PRODUCCION)) {
            var ordenes = s.listar(OrdenProduccion.class).stream()
                    .filter(o -> ProduccionService.visible(o, usuario)).toList();
            long pendientes = ordenes.stream().filter(o -> o.getEstado() == OrdenProduccion.Estado.PENDIENTE).count();
            long enProceso = ordenes.stream().filter(o -> o.getEstado() == OrdenProduccion.Estado.EN_PROCESO).count();
            indicadores.add(new Indicador("Órdenes pendientes", String.valueOf(pendientes), "Listas para revisar"));
            indicadores.add(new Indicador("En producción", String.valueOf(enProceso), "Órdenes iniciadas"));
        }
        if ((rol == ADMIN || rol == CAJERO) && habilitado(Modulo.CAJA)) {
            long abiertas = s.listar(Caja.class).stream().filter(c -> c.getCierre() == null)
                    .filter(c -> rol == ADMIN || usuario.getUsername().equals(c.getUsuario())).count();
            indicadores.add(new Indicador("Cajas abiertas", String.valueOf(abiertas), "Al momento de la consulta"));
        }
        if ((rol == ADMIN || rol == CAJERO) && habilitado(Modulo.PEDIDOS)) {
            long enCola = pedidos.findByEmpresaIdOrderByFechaCreacionDesc(s.ctx.empresaId()).stream()
                    .filter(p -> p.getEstado() != Pedido.Estado.CANCELADO && p.getEstado() != Pedido.Estado.ENTREGADO)
                    .filter(p -> rol == ADMIN || p.getUsuario() != null && usuario.getId().equals(p.getUsuario().getId())).count();
            indicadores.add(new Indicador("Pedidos en cola", String.valueOf(enCola), "Pendientes de entrega"));
        }
        if (rol == ADMIN && habilitado(Modulo.COMPRAS)) {
            long compras = s.listar(Compra.class).stream().filter(c -> c.getEstado() == Compra.Estado.ORDENADA
                    || c.getEstado() == Compra.Estado.PARCIAL).count();
            indicadores.add(new Indicador("Compras por recibir", String.valueOf(compras), "Órdenes con saldo pendiente"));
        }
        if (rol == ADMIN && habilitado(Modulo.INVENTARIO)) {
            long mermas = s.listar(Merma.class).stream().filter(m -> m.getCreado().toLocalDate().equals(hoy)).count();
            indicadores.add(new Indicador("Mermas de hoy", String.valueOf(mermas), "Registros de pérdida"));
        }
        return new Resumen(indicadores, puntos, alertas.stream().limit(12).toList());
    }

    private static int porcentaje(BigDecimal valor, BigDecimal maximo) {
        return maximo.signum() == 0 ? 0 : valor.multiply(BigDecimal.valueOf(100)).divide(maximo, 0, RoundingMode.HALF_UP).intValue();
    }
}
