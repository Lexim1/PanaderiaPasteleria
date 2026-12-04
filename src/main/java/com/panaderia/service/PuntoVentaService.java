package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.VentaRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.panaderia.domain.Usuario.Rol.CAJERO;
import static com.panaderia.service.OperacionSoporte.dinero;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class PuntoVentaService {
    private final OperacionSoporte s;
    private final CatalogoService catalogo;
    private final VentaService ventas;
    private final VentaRepository registros;
    private final ModulosService modulos;
    private final PermisosService permisos;
    private final PromocionesService promociones;

    public record Opcion(Long id, String nombre, Long sucursalId, boolean efectivo, boolean requiereReferencia) {}
    public record ClientePos(Long id, String nombre, String documento) {}
    public record Datos(List<CatalogoService.Ficha> productos, List<Opcion> sucursales, List<Opcion> medios,
                        List<Opcion> turnos, List<Opcion> almacenes, List<Opcion> cajas, List<ClientePos> clientes,
                        boolean controlaCaja, boolean permiteDescuento, boolean puedeCobrar) {}
    public record SolicitudCotizacion(@NotNull Long sucursalId, Long almacenId,
                                      @NotEmpty @Size(max=100) List<@NotNull @Valid VentaItem> items,
                                      @NotNull @PositiveOrZero @Digits(integer=9,fraction=2) BigDecimal descuento,
                                      Long clienteId,@Size(max=40) String codigoCupon) {
        public SolicitudCotizacion(Long sucursalId,Long almacenId,List<VentaItem> items,BigDecimal descuento){this(sucursalId,almacenId,items,descuento,null,null);}
    }
    public record Cobro(@NotNull @Valid SolicitudCotizacion carrito, @NotNull UUID solicitudId, Long clienteId,
                        Long medioId, Long cajaId, @Size(max=255) String referencia,
                        @Size(max=255) String motivoDescuento,
                        @NotNull @Positive @Digits(integer=9,fraction=2) BigDecimal totalEsperado,
                        @Positive @Digits(integer=9,fraction=2) BigDecimal efectivoRecibido,Boolean credito,java.time.LocalDate vencimiento) {
        public Cobro(SolicitudCotizacion carrito,UUID solicitudId,Long clienteId,Long medioId,Long cajaId,String referencia,String motivoDescuento,BigDecimal totalEsperado,BigDecimal efectivoRecibido){this(carrito,solicitudId,clienteId,medioId,cajaId,referencia,motivoDescuento,totalEsperado,efectivoRecibido,false,null);}
    }
    public record Linea(Long productoId, String producto, int cantidad, BigDecimal precio, BigDecimal subtotal) {}
    public record Cotizacion(List<Linea> lineas, BigDecimal subtotal, BigDecimal descuento,
                             BigDecimal base, BigDecimal impuesto, BigDecimal total,List<PromocionesService.Beneficio> beneficios) {}
    public record VentaPos(Long id, LocalDateTime fecha, String cliente, String sucursal, Venta.Estado estado,
                           BigDecimal total) {}
    public record Ticket(Long id, LocalDateTime fecha, String negocio, String sucursal, String cajero, String cliente,
                         String medio, Venta.Estado estado, List<Linea> lineas, BigDecimal subtotal,
                         BigDecimal descuento, BigDecimal impuesto, BigDecimal total, BigDecimal recibido, BigDecimal vuelto) {}

    public Datos datos() {
        s.permiso(CAJERO);
        var empresa = s.ctx.empresaId();
        var usuario = s.ctx.usuario();
        var configuraciones = s.listar(ConfiguracionOperativa.class).stream().filter(RegistroEmpresa::isActivo).toList();
        boolean caja = modulos.habilitado(empresa, Modulo.CAJA);
        var cajas = caja && permisos.permite(usuario, Modulo.CAJA, true) ? s.listar(Caja.class).stream().filter(c -> c.getCierre() == null)
                .filter(c -> usuario.getRol()==Usuario.Rol.ADMIN || c.getUsuario().equals(usuario.getUsername()))
                .map(c -> new Opcion(c.getId(), c.getUsuario() + " · " + c.getTurno().getNombre(),
                        c.getSucursal().getId(), true, false)).toList() : List.<Opcion>of();
        var clientes = modulos.habilitado(empresa, Modulo.CLIENTES) && permisos.permite(s.ctx.usuario(), Modulo.CLIENTES, false) ? s.listar(Cliente.class).stream()
                .filter(RegistroEmpresa::isActivo).map(c -> new ClientePos(c.getId(), c.getNombre(), c.getDocumento()))
                .toList() : List.<ClientePos>of();
        return new Datos(catalogo.listar().stream().filter(CatalogoService.Ficha::activo).toList(),
                opciones(configuraciones, ConfiguracionOperativa.Tipo.SUCURSAL),
                opciones(configuraciones, ConfiguracionOperativa.Tipo.MEDIO_PAGO),
                opciones(configuraciones, ConfiguracionOperativa.Tipo.TURNO),
                opciones(s.existencias.almacenes(), ConfiguracionOperativa.Tipo.ALMACEN), cajas, clientes, caja, s.ctx.admin(),
                permisos.permite(usuario, Modulo.VENTAS, true));
    }

    public Map<Long,BigDecimal> stock(Long sucursalId, Long almacenId) {
        s.permiso(CAJERO);
        s.configuracion(sucursalId, ConfiguracionOperativa.Tipo.SUCURSAL);
        var almacen = s.existencias.almacen(almacenId, sucursalId);
        return s.existencias.disponiblesProductos(s.productos.findByEmpresaId(s.ctx.empresaId()), almacen);
    }

    private static List<Opcion> opciones(List<ConfiguracionOperativa> configuraciones, ConfiguracionOperativa.Tipo tipo) {
        return configuraciones.stream().filter(c -> c.getTipo() == tipo)
                .sorted(Comparator.comparing(ConfiguracionOperativa::getNombre))
                .map(c -> new Opcion(c.getId(), c.getNombre(), c.getSucursal() == null ? null : c.getSucursal().getId(),
                        "EFECTIVO".equalsIgnoreCase(c.getClase()), c.isRequiereReferencia())).toList();
    }

    public Cotizacion cotizar(SolicitudCotizacion d) {
        s.permiso(CAJERO);
        s.configuracion(d.sucursalId(), ConfiguracionOperativa.Tipo.SUCURSAL);
        var almacen = s.existencias.almacen(d.almacenId(), d.sucursalId());
        if (d.descuento().signum() > 0) s.permiso();
        var productos = s.productos.findByEmpresaId(s.ctx.empresaId()).stream()
                .filter(Producto::isActivo).collect(Collectors.toMap(Producto::getId, Function.identity()));
        var lineas = new ArrayList<Linea>();
        var vistos = new HashSet<Long>();
        BigDecimal subtotal = BigDecimal.ZERO;
        for (var item : d.items()) {
            var producto = productos.get(item.productoId());
            if (producto == null) throw new NoSuchElementException("Producto no disponible");
            if (!vistos.add(item.productoId())) throw new IllegalArgumentException("Agrupe las cantidades del mismo producto");
            if (s.existencias.disponible(ExistenciasService.Articulo.de(producto), almacen)
                    .compareTo(BigDecimal.valueOf(item.cantidad())) < 0)
                throw new NegocioException("Stock insuficiente para " + producto.etiqueta());
            var importe = dinero(producto.getPrecio().multiply(BigDecimal.valueOf(item.cantidad())));
            lineas.add(new Linea(producto.getId(), producto.etiqueta(), item.cantidad(), producto.getPrecio(), importe));
            subtotal = subtotal.add(importe);
        }
        var t = ventas.tributoVigente();
        var beneficio=promociones.calcular(d.items(),d.clienteId(),d.codigoCupon(),d.descuento());
        var calculo = ventas.calcularConfigurado(subtotal, beneficio.descuento(), t);
        return new Cotizacion(lineas, subtotal, beneficio.descuento(), calculo.base(), calculo.impuesto(), calculo.total(),beneficio.beneficios());
    }

    @Transactional
    public Ticket cobrar(Cobro d) {
        s.iniciar(CAJERO);
        var usuario = s.ctx.usuario().getUsername();
        String solicitud = d.solicitudId().toString();
        String huella = HuellaOperacion.de(d);
        var previa = registros.findByEmpresaIdAndSolicitudPos(s.ctx.empresaId(), solicitud);
        if (previa.isPresent()) {
            var venta = previa.get();
            if (!usuario.equals(venta.getUsuario()) || !huella.equals(venta.getHuellaPos()))
                throw new NegocioException("Esta solicitud ya corresponde a otro cobro");
            return ticket(venta);
        }
        if (d.clienteId() != null) {
            if (!modulos.habilitado(s.ctx.empresaId(), Modulo.CLIENTES)) throw new NegocioException("El módulo de clientes no está habilitado");
            permisos.exigir(s.ctx.usuario(), Modulo.CLIENTES, false);
        }
        var solicitudCotizacion=new SolicitudCotizacion(d.carrito().sucursalId(),d.carrito().almacenId(),d.carrito().items(),d.carrito().descuento(),d.clienteId(),d.carrito().codigoCupon());
        var cotizacion = cotizar(solicitudCotizacion);
        if (cotizacion.total().compareTo(d.totalEsperado()) != 0)
            throw new NegocioException("El total cambió. Actualice la cotización antes de cobrar.");
        if(Boolean.TRUE.equals(d.credito())){
            if(d.efectivoRecibido()!=null||d.cajaId()!=null)throw new IllegalArgumentException("El crédito sin abono no recibe efectivo ni afecta caja");
            var venta=ventas.crear(new VentaEntrada(d.clienteId(),d.carrito().sucursalId(),d.carrito().items(),d.carrito().descuento(),d.motivoDescuento(),null,true,d.vencimiento(),d.carrito().codigoCupon()),d.carrito().almacenId());
            venta.setSolicitudPos(solicitud);venta.setHuellaPos(huella);return ticket(venta,"Crédito · pendiente de pago");
        }
        if(d.medioId()==null)throw new IllegalArgumentException("Seleccione el medio de pago");
        var medio = s.configuracion(d.medioId(), ConfiguracionOperativa.Tipo.MEDIO_PAGO);
        boolean efectivo = "EFECTIVO".equalsIgnoreCase(medio.getClase());
        boolean controlaCaja = modulos.habilitado(s.ctx.empresaId(), Modulo.CAJA);
        BigDecimal recibido = d.efectivoRecibido();
        if (efectivo) {
            if (controlaCaja && d.cajaId() == null) throw new NegocioException("Abra una caja para cobrar en efectivo");
            if (recibido == null || recibido.compareTo(cotizacion.total()) < 0)
                throw new IllegalArgumentException("El efectivo recibido debe cubrir el total");
        } else if (d.cajaId() != null || recibido != null) {
            throw new IllegalArgumentException("Los cobros digitales requieren el total exacto y su referencia cuando corresponde");
        }
        if (d.cajaId() != null && !controlaCaja) throw new NegocioException("El módulo de caja no está habilitado");
        var venta = ventas.crear(new VentaEntrada(d.clienteId(), d.carrito().sucursalId(), d.carrito().items(),
                d.carrito().descuento(), d.motivoDescuento(), new PagoEntrada(d.medioId(), cotizacion.total(), d.referencia(), d.cajaId()),false,null,d.carrito().codigoCupon()),
                d.carrito().almacenId());
        venta.setSolicitudPos(solicitud);
        venta.setHuellaPos(huella);
        venta.setEfectivoRecibido(efectivo ? recibido : null);
        venta.setVuelto(efectivo ? dinero(recibido.subtract(venta.getTotal())) : null);
        return ticket(venta, medio.getNombre());
    }

    public List<VentaPos> historial() {
        s.permiso(CAJERO);
        var empresa = s.ctx.empresaId();
        var ventas = s.ctx.admin() ? registros.findTop50ByEmpresaIdOrderByIdDesc(empresa)
                : registros.findTop50ByEmpresaIdAndUsuarioOrderByIdDesc(empresa, s.ctx.usuario().getUsername());
        return ventas.stream().map(v -> new VentaPos(v.getId(), v.getCreado(), cliente(v), v.getSucursal().getNombre(),
                v.getEstado(), v.getTotal())).toList();
    }

    public Ticket ticket(Long id) {
        s.permiso(CAJERO);
        return ticket(s.obtener(Venta.class, id));
    }

    private Ticket ticket(Venta venta) {
        if (!s.ctx.admin() && !venta.getUsuario().equals(s.ctx.usuario().getUsername()))
            throw new NoSuchElementException("Venta no encontrada");
        String medio = s.listar(PagoOperacion.class).stream().filter(p -> p.getVenta() != null && p.getVenta().getId().equals(venta.getId()))
                .map(p -> p.getMedio().getNombre()).findFirst().orElse(venta.isCredito()?"Crédito · pendiente de pago":"Sin medio registrado");
        return ticket(venta, medio);
    }

    private Ticket ticket(Venta v, String medio) {
        var empresa = v.getEmpresa();
        var lineas = v.getDetalles().stream().map(d -> new Linea(d.getProducto().getId(),
                d.getNombreVendido() == null ? d.getProducto().etiqueta() : d.getNombreVendido(),
                d.getCantidad(), d.getPrecioUnitario(), d.getSubtotal())).toList();
        return new Ticket(v.getId(), v.getCreado(), Objects.toString(empresa.getNombreComercial(), empresa.getRazonSocial()),
                v.getSucursal().getNombre(), v.getUsuario(), cliente(v), medio, v.getEstado(), lineas,
                v.getSubtotal(), v.getDescuento(), v.getImpuesto(), v.getTotal(), v.getEfectivoRecibido(), v.getVuelto());
    }

    private static String cliente(Venta v) {
        return v.getCliente() == null ? "Público general" : v.getCliente().getNombre();
    }
}
