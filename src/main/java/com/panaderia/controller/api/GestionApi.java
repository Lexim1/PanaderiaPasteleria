package com.panaderia.controller.api;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import java.math.*;
import java.time.*;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.*;

/** The panel uses session + CSRF at /gestion/api; Postman uses Basic at /api/gestion. */
@RestController @RequestMapping({"/api/gestion","/gestion/api"}) @RequiredArgsConstructor @Transactional(readOnly=true)
public class GestionApi {
    private final OperacionSoporte s;
    private final MaestrosService maestros;
    private final CompraService compras;
    private final ProduccionService produccion;
    private final VentaService ventas;
    private final ComprobanteService comprobantes;
    private final ComplementosService complementos;
    private final PedidoService pedidos;
    private final EmpresaContexto contexto;
    private final PermisosService permisos;
    @GetMapping("/encargos") public List<com.panaderia.dto.PedidoRespuesta> encargos(){s.permiso(CAJERO,PRODUCCION,PANADERO);return pedidos.listar().stream().map(com.panaderia.dto.PedidoRespuesta::desde).toList();}
    @PostMapping("/pedidos/{id}/cancelar") @Transactional public com.panaderia.dto.PedidoRespuesta cancelarPedido(@PathVariable Long id,@Valid @RequestBody Motivo d){return complementos.cancelar(id,d);}
    @PutMapping("/productos/{id}/configuracion") @Transactional public Producto configurarProducto(@PathVariable Long id,@Valid @RequestBody ComplementosService.ProductoConfiguracion d){return complementos.configurar(id,d);}
    @GetMapping("/productos/{id}/precios") public List<HistorialPrecio> precios(@PathVariable Long id){s.permiso();s.catalogoProductos().stream().filter(p->p.id().equals(id)).findFirst().orElseThrow(()->new NoSuchElementException("Producto no encontrado"));return s.listar(HistorialPrecio.class).stream().filter(h->h.getProducto().getId().equals(id)).toList();}
    @PostMapping("/pedidos/{id}/reprogramar") @Transactional public com.panaderia.dto.PedidoRespuesta reprogramar(@PathVariable Long id,@Valid @RequestBody ComplementosService.Programacion d){return complementos.reprogramar(id,d);}
    @PostMapping("/pedidos/{id}/anticipos") @Transactional @ResponseStatus(HttpStatus.CREATED) public AnticipoPedido anticipo(@PathVariable Long id,@Valid @RequestBody PagoEntrada d){return complementos.anticipo(id,d);}
    @GetMapping("/catalogos/productos") public List<com.panaderia.dto.ProductoRespuesta> productos(){s.permiso(CAJERO,ALMACEN,PRODUCCION,PANADERO);permisos.exigir(contexto.usuario(),Modulo.CATALOGO,false);return s.catalogoProductos();}
    @GetMapping("/catalogos/insumos") public List<com.panaderia.dto.InsumoRespuesta> insumos(){s.permiso(COMPRADOR,ALMACEN,PRODUCCION,PANADERO);permisos.exigir(contexto.usuario(),Modulo.INSUMOS,false);return s.catalogoInsumos();}

    private Class<? extends RegistroEmpresa> tipo(String modulo){
        return switch(modulo){
            case "clientes"->{s.permiso(CAJERO);yield Cliente.class;}
            case "proveedores"->{s.permiso(COMPRADOR,ALMACEN);yield Proveedor.class;}
            case "configuracion"->{s.permiso(CAJERO,COMPRADOR,ALMACEN,PRODUCCION,PANADERO);yield ConfiguracionOperativa.class;}
            case "compras"->{s.permiso(COMPRADOR,ALMACEN);yield Compra.class;}
            case "recetas"->{s.permiso(PRODUCCION,PANADERO);yield Receta.class;}
            case "produccion"->{s.permiso(PRODUCCION,PANADERO);yield OrdenProduccion.class;}
            case "ventas"->{s.permiso(CAJERO);yield Venta.class;}
            case "cajas"->{s.permiso(CAJERO);yield Caja.class;}
            case "tributacion"->{s.permiso(CAJERO);yield ConfiguracionTributaria.class;}
            case "series"->{s.permiso(CAJERO);yield SerieComprobante.class;}
            case "comprobantes"->{s.permiso(CAJERO);yield Comprobante.class;}
            case "mermas"->{s.permiso(ALMACEN,PRODUCCION);yield Merma.class;}
            case "movimientos-producto"->{s.permiso(ALMACEN,PRODUCCION);yield MovimientoProducto.class;}
            case "auditoria"->{s.permiso();yield Auditoria.class;}
            default->throw new NoSuchElementException("Módulo no encontrado");
        };
    }
    @GetMapping("/{modulo}") public List<? extends RegistroEmpresa> listar(@PathVariable String modulo,@RequestParam(required=false) String q,@RequestParam(required=false) Boolean activo,@RequestParam(required=false) LocalDate desde,@RequestParam(required=false) LocalDate hasta){
        if(desde!=null&&hasta!=null&&hasta.isBefore(desde))throw new IllegalArgumentException("Rango de fechas inválido");
        List<? extends RegistroEmpresa> datos = modulo.equals("produccion") ? produccion.ordenes() : s.listar(tipo(modulo));
        return datos.stream().filter(this::visibleParaCajero).filter(r->activo==null||r.isActivo()==activo).filter(r->desde==null||!r.getCreado().toLocalDate().isBefore(desde)).filter(r->hasta==null||!r.getCreado().toLocalDate().isAfter(hasta)).filter(r->{if(q==null||q.isBlank())return true;String texto=r instanceof Cliente c?c.getNombre()+" "+c.getDocumento()+" "+c.getContacto():r instanceof Proveedor p?p.getNombre()+" "+p.getDocumento():r instanceof Comprobante c?c.getSerie().getSerie()+" "+c.getNumero()+" "+c.getClienteNombre()+" "+c.getEstado():r instanceof ConfiguracionOperativa c?c.getId()+" "+c.getNombre()+" "+c.getTipo()+" "+Objects.toString(c.getAbreviatura(),""):r instanceof Receta c?c.getId()+" "+c.getProducto().getNombre()+" "+Objects.toString(c.getNombre(),""):r.getId().toString();return texto.toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT));}).toList();
    }
    @GetMapping("/{modulo}/{id}") public RegistroEmpresa obtener(@PathVariable String modulo,@PathVariable Long id){
        var registro=s.obtener(tipo(modulo),id);
        if(registro instanceof OrdenProduccion orden)produccion.validarAcceso(orden);
        if(!visibleParaCajero(registro))throw new NoSuchElementException("Registro no encontrado");
        return registro;
    }
    private boolean visibleParaCajero(RegistroEmpresa registro) {
        String titular = registro instanceof Venta v ? v.getUsuario() : registro instanceof Caja c ? c.getUsuario() : null;
        return titular == null || contexto.admin() || titular.equals(contexto.usuario().getUsername());
    }
    @DeleteMapping("/{modulo}/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional public void desactivar(@PathVariable String modulo,@PathVariable Long id){maestros.desactivar(modulo,id);}
    @PostMapping("/clientes") @ResponseStatus(HttpStatus.CREATED) @Transactional public Cliente cliente(@Valid @RequestBody ClienteEntrada d){return maestros.cliente(null,d);}
    @PutMapping("/clientes/{id}") @Transactional public Cliente clienteEditar(@PathVariable Long id,@Valid @RequestBody ClienteEntrada d){return maestros.cliente(id,d);}
    @PostMapping("/proveedores") @ResponseStatus(HttpStatus.CREATED) @Transactional public Proveedor proveedor(@Valid @RequestBody ProveedorEntrada d){return maestros.proveedor(null,d);}
    @PutMapping("/proveedores/{id}") @Transactional public Proveedor proveedorEditar(@PathVariable Long id,@Valid @RequestBody ProveedorEntrada d){return maestros.proveedor(id,d);}
    @PostMapping("/configuracion") @ResponseStatus(HttpStatus.CREATED) @Transactional public ConfiguracionOperativa config(@Valid @RequestBody ConfigEntrada d){return maestros.configuracion(null,d);}
    @PutMapping("/configuracion/{id}") @Transactional public ConfiguracionOperativa configEditar(@PathVariable Long id,@Valid @RequestBody ConfigEntrada d){return maestros.configuracion(id,d);}
    @GetMapping("/empresa") public Empresa empresa(){s.permiso();return s.ctxUsuarioEmpresa();}
    @PutMapping("/empresa") @Transactional public Empresa empresaEditar(@Valid @RequestBody EmpresaEntrada d){return maestros.empresa(d);}
    @GetMapping("/usuarios") public List<Map<String,Object>> usuarios(){return maestros.usuarios();}
    @GetMapping("/usuarios/{id}") public Map<String,Object> usuarioDetalle(@PathVariable Long id){return maestros.consultarUsuario(id);}
    @DeleteMapping("/usuarios/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional
    public void usuarioEliminar(@PathVariable Long id){maestros.desactivarUsuario(id);}
    @PostMapping("/usuarios") @ResponseStatus(HttpStatus.CREATED) @Transactional public Map<String,Object> usuario(@Valid @RequestBody UsuarioEntrada d){return maestros.usuario(null,d);}
    @PutMapping("/usuarios/{id}") @Transactional public Map<String,Object> usuarioEditar(@PathVariable Long id,@Valid @RequestBody UsuarioEntrada d){return maestros.usuario(id,d);}
    @PostMapping("/clave") @ResponseStatus(HttpStatus.NO_CONTENT) @Transactional public void clave(@Valid @RequestBody ClaveEntrada d){maestros.cambiarClave(d);}
    @PostMapping("/compras") @ResponseStatus(HttpStatus.CREATED) @Transactional public Compra compra(@Valid @RequestBody CompraEntrada d){return compras.guardar(null,d);}
    @PutMapping("/compras/{id}") @Transactional public Compra compraEditar(@PathVariable Long id,@Valid @RequestBody CompraEntrada d){return compras.guardar(id,d);}
    @PostMapping("/compras/{id}/ordenar") @Transactional public Compra ordenar(@PathVariable Long id){return compras.ordenar(id);}
    @PostMapping("/compras/{id}/recibir") @Transactional public Compra recibir(@PathVariable Long id,@Valid @RequestBody(required=false) RecepcionEntrada entrada){return compras.recibir(id,entrada);}
    @GetMapping("/compras/{id}/recepciones") public List<RecepcionCompra> recepciones(@PathVariable Long id){return compras.recepciones(id);}
    @PostMapping("/compras/{id}/cancelar") @Transactional public Compra cancelarCompra(@PathVariable Long id,@Valid @RequestBody Motivo d){return compras.cancelar(id,d);}
    @PostMapping("/compras/{id}/pagos") @ResponseStatus(HttpStatus.CREATED) @Transactional public PagoOperacion pagoCompra(@PathVariable Long id,@Valid @RequestBody PagoEntrada d){return compras.pagar(id,d);}
    @GetMapping("/compras/{id}/pagos") public List<PagoOperacion> pagosCompra(@PathVariable Long id){s.permiso(COMPRADOR);s.obtener(Compra.class,id);return s.listar(PagoOperacion.class).stream().filter(p->p.getCompra()!=null&&p.getCompra().getId().equals(id)).toList();}
    @GetMapping("/ventas/{id}/pagos") public List<PagoOperacion> pagosVenta(@PathVariable Long id){obtener("ventas",id);return s.listar(PagoOperacion.class).stream().filter(p->p.getVenta()!=null&&p.getVenta().getId().equals(id)).toList();}
    @GetMapping("/proveedores/{id}/compras") public List<Compra> historialProveedor(@PathVariable Long id){s.permiso(COMPRADOR);s.obtener(Proveedor.class,id);return s.listar(Compra.class).stream().filter(c->c.getProveedor().getId().equals(id)).toList();}
    @GetMapping("/clientes/{id}/ventas") public List<Venta> historialCliente(@PathVariable Long id){s.permiso(CAJERO);s.obtener(Cliente.class,id);return s.listar(Venta.class).stream().filter(v->v.getCliente()!=null&&v.getCliente().getId().equals(id)).toList();}
    @PostMapping("/recetas") @ResponseStatus(HttpStatus.CREATED) @Transactional public Receta receta(@Valid @RequestBody RecetaEntrada d){return produccion.receta(null,d);}
    @PutMapping("/recetas/{id}") @Transactional public Receta versionReceta(@PathVariable Long id,@Valid @RequestBody RecetaEntrada d){return produccion.receta(id,d);}
    @GetMapping("/recetas/{id}/escalar") public Map<String,Object> escalar(@PathVariable Long id,@RequestParam BigDecimal cantidad){return produccion.escalar(id,cantidad);}
    @PostMapping("/produccion") @ResponseStatus(HttpStatus.CREATED) @Transactional public OrdenProduccion producir(@Valid @RequestBody ProduccionEntrada d){return produccion.crear(d);}
    @PostMapping("/produccion/pedidos/{id}") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public OrdenProduccion producirPedido(@PathVariable Long id,@Valid @RequestBody ProduccionService.DesdePedido d){return produccion.desdePedido(id,d);}
    @PutMapping("/produccion/{id}/asignacion") @Transactional
    public OrdenProduccion asignar(@PathVariable Long id,@Valid @RequestBody ProduccionService.Asignacion d){return produccion.asignar(id,d);}
    @GetMapping("/produccion/{id}/avances")
    public List<AvanceProduccion> avances(@PathVariable Long id){return produccion.avances(id);}
    @PatchMapping("/produccion/{id}/estado") @Transactional public OrdenProduccion estadoProduccion(@PathVariable Long id,@Valid @RequestBody EstadoProduccion d){return produccion.estado(id,d);}
    @PostMapping("/produccion/{id}/finalizar") @Transactional public OrdenProduccion finalizar(@PathVariable Long id,@Valid @RequestBody ResultadoProduccion d){return produccion.finalizar(id,d);}
    @PostMapping("/mermas") @ResponseStatus(HttpStatus.CREATED) @Transactional public Merma merma(@Valid @RequestBody MermaEntrada d){return produccion.merma(d);}
    @PostMapping("/productos/{id}/stock") @Transactional public com.panaderia.dto.ProductoRespuesta stock(@PathVariable Long id,@Valid @RequestBody StockEntrada d){return com.panaderia.dto.ProductoRespuesta.desde(produccion.ajustar(id,d));}
    @PostMapping("/tributacion") @ResponseStatus(HttpStatus.CREATED) @Transactional public ConfiguracionTributaria tributo(@Valid @RequestBody TributoEntrada d){return ventas.tributacion(d);}
    @PostMapping("/ventas") @ResponseStatus(HttpStatus.CREATED) @Transactional public Venta venta(@Valid @RequestBody VentaEntrada d){return ventas.crear(d);}
    @PostMapping("/ventas/{id}/anular") @Transactional public Venta anularVenta(@PathVariable Long id,@Valid @RequestBody Motivo d){return ventas.anular(id,d);}
    @PostMapping("/cajas") @ResponseStatus(HttpStatus.CREATED) @Transactional public Caja abrirCaja(@Valid @RequestBody CajaEntrada d){return ventas.abrir(d);}
    @PostMapping("/cajas/{id}/movimientos") @ResponseStatus(HttpStatus.CREATED) @Transactional public MovimientoCaja movimiento(@PathVariable Long id,@Valid @RequestBody MovimientoCajaEntrada d){return ventas.movimiento(id,d);}
    @GetMapping("/cajas/{id}/movimientos") public List<MovimientoCaja> movimientos(@PathVariable Long id){obtener("cajas",id);return s.listar(MovimientoCaja.class).stream().filter(m->m.getCaja().getId().equals(id)).toList();}
    @PostMapping("/cajas/{id}/cerrar") @Transactional public Caja cerrarCaja(@PathVariable Long id,@Valid @RequestBody CierreCaja d){return ventas.cerrar(id,d);}
    @PostMapping("/series") @ResponseStatus(HttpStatus.CREATED) @Transactional public SerieComprobante serie(@Valid @RequestBody SerieEntrada d){return comprobantes.serie(d);}
    @PostMapping("/comprobantes") @ResponseStatus(HttpStatus.CREATED) @Transactional public Comprobante comprobante(@Valid @RequestBody ComprobanteEntrada d){return comprobantes.emitir(d);}
    @PostMapping("/comprobantes/{id}/anular") @Transactional public Comprobante anularComprobante(@PathVariable Long id,@Valid @RequestBody Motivo d){return comprobantes.anular(id,d);}
    @GetMapping("/reportes") public Map<String,Object> reportes(@RequestParam(required=false) LocalDate desde,@RequestParam(required=false) LocalDate hasta){
        s.permiso();if(desde!=null&&hasta!=null&&hasta.isBefore(desde))throw new IllegalArgumentException("Rango inválido");
        var lista=s.listar(Venta.class).stream().filter(v->v.getEstado()==Venta.Estado.CONFIRMADA).filter(v->desde==null||!v.getCreado().toLocalDate().isBefore(desde)).filter(v->hasta==null||!v.getCreado().toLocalDate().isAfter(hasta)).toList();
        var resumen=new LinkedHashMap<String,Object>();resumen.put("ventas",lista);resumen.put("total",lista.stream().map(Venta::getTotal).reduce(BigDecimal.ZERO,BigDecimal::add));resumen.put("baseImponible",lista.stream().map(Venta::getBaseImponible).reduce(BigDecimal.ZERO,BigDecimal::add));resumen.put("impuestos",lista.stream().map(Venta::getImpuesto).reduce(BigDecimal.ZERO,BigDecimal::add));resumen.put("descuentos",lista.stream().map(Venta::getDescuento).reduce(BigDecimal.ZERO,BigDecimal::add));
        resumen.put("compras",s.listar(Compra.class));resumen.put("produccion",s.listar(OrdenProduccion.class));resumen.put("mermas",s.listar(Merma.class));resumen.put("cajas",s.listar(Caja.class));return resumen;
    }
}
