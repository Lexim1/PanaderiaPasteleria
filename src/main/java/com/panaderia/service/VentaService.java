package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.exception.NegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.*;
import static com.panaderia.service.OperacionSoporte.dinero;

@Service @RequiredArgsConstructor @Transactional
public class VentaService {
    private final OperacionSoporte s;
    private final PermisosService permisos;
    private final PromocionesService promociones;
    private final PoliticaService politicas;
    private final CobrosService cobros;
    @Transactional(readOnly=true) public BigDecimal totalHoy(){return s.listar(Venta.class).stream().filter(v->v.getEstado()==Venta.Estado.CONFIRMADA&&v.getCreado().toLocalDate().equals(LocalDate.now())).map(Venta::getTotal).reduce(BigDecimal.ZERO,BigDecimal::add);}
    public ConfiguracionTributaria tributacion(TributoEntrada d){
        s.iniciar();var t=new ConfiguracionTributaria();t.setPorcentaje(d.porcentaje());t.setIncluido(d.incluido());t.setVigenteDesde(d.vigenteDesde());t.setMotivo(d.motivo());t.setUsuario(s.ctx.usuario().getUsername());s.nuevo(t);s.auditar("TRIBUTACION","VERSIONAR",t.getId(),"Porcentaje="+d.porcentaje()+", incluido="+d.incluido()+", motivo="+d.motivo());return t;
    }
    public Venta crear(VentaEntrada d){
        return crear(d, null);
    }
    public Venta crear(VentaEntrada d, Long almacenId) {
        s.iniciar(CAJERO);var suc=s.configuracion(d.sucursalId(),ConfiguracionOperativa.Tipo.SUCURSAL);
        var almacen=s.existencias.almacen(almacenId, suc.getId());
        var t=tributoVigente();
        var v=new Venta();v.setSucursal(suc);v.setAlmacen(almacen);v.setTributacion(t);v.setUsuario(s.ctx.usuario().getUsername());
        if(d.clienteId()!=null){var c=s.obtener(Cliente.class,d.clienteId());s.activo(c);v.setCliente(c);}
        if(d.descuento().signum()>0){s.permiso();if(d.motivoDescuento()==null||d.motivoDescuento().isBlank())throw new IllegalArgumentException("El descuento requiere motivo");}
        var beneficio=promociones.calcular(d.items(),d.clienteId(),d.codigoCupon(),d.descuento());
        if(Boolean.TRUE.equals(d.credito())){
            if(v.getCliente()==null||v.getCliente().getDocumento()==null||v.getCliente().getDocumento().isBlank())throw new NegocioException("El crédito requiere un cliente identificado con documento");
            if(d.vencimiento()==null||d.vencimiento().isBefore(LocalDate.now()))throw new NegocioException("Indique una fecha de vencimiento vigente");
        }else if(d.pago()==null)throw new NegocioException("La venta al contado requiere pago");
        v.setCredito(Boolean.TRUE.equals(d.credito()));v.setVencimiento(v.isCredito()?d.vencimiento():null);
        s.nuevo(v);BigDecimal subtotal=BigDecimal.ZERO;var ids=new HashSet<Long>();
        for(var item:d.items().stream().sorted(Comparator.comparing(VentaItem::productoId)).toList()){
            if(!ids.add(item.productoId()))throw new IllegalArgumentException("No repita productos; agrupe cantidades");
            var p=s.producto(item.productoId());if(!p.isActivo()||p.getPrecio()==null||p.getPrecio().signum()<=0)throw new NegocioException("Producto inactivo o sin precio vigente");
            s.stockProducto(p,almacen,-item.cantidad(),null,MovimientoExistencia.Tipo.SALIDA,"Venta #"+v.getId(),"VENTA:"+v.getId());var det=new DetalleVenta();det.setEmpresa(v.getEmpresa());det.setVenta(v);det.setProducto(p);det.setNombreVendido(p.etiqueta());det.setCantidad(item.cantidad());det.setPrecioUnitario(p.getPrecio());det.setSubtotal(dinero(p.getPrecio().multiply(BigDecimal.valueOf(item.cantidad()))));v.getDetalles().add(det);subtotal=subtotal.add(det.getSubtotal());
        }
        var calculo=calcularConfigurado(subtotal,beneficio.descuento(),t);v.setSubtotal(subtotal);v.setDescuento(beneficio.descuento());v.setMotivoDescuento(d.motivoDescuento());v.setBaseImponible(calculo.base());v.setImpuesto(calculo.impuesto());v.setTotal(calculo.total());
        if(d.pago()!=null){
            if(d.pago().monto().compareTo(v.getTotal())>0||(!v.isCredito()&&d.pago().monto().compareTo(v.getTotal())!=0))throw new NegocioException("Registre el importe aplicado, sin vuelto. Total calculado: "+v.getTotal());
            var pago=cobros.pagoVenta(v,d.pago());v.setPagado(pago.getMonto());
        }
        promociones.registrar(v,beneficio);
        s.auditar("VENTAS","CONFIRMAR",v.getId(),"Total="+v.getTotal()+", crédito="+v.isCredito()+", descuento="+v.getDescuento()+", motivo="+Objects.toString(v.getMotivoDescuento(),""));return v;
    }
    ConfiguracionTributaria tributoVigente() {
        var ahora = LocalDateTime.now();
        return s.listar(ConfiguracionTributaria.class).stream()
                .filter(t -> t.isActivo() && !t.getVigenteDesde().isAfter(ahora))
                .max(Comparator.comparing(ConfiguracionTributaria::getVigenteDesde).thenComparing(ConfiguracionTributaria::getId))
                .orElseThrow(() -> new NegocioException("Configure los impuestos vigentes antes de vender"));
    }
    public record Calculo(BigDecimal base,BigDecimal impuesto,BigDecimal total){}
    Calculo calcularConfigurado(BigDecimal subtotal,BigDecimal descuento,ConfiguracionTributaria t){
        if(descuento.signum()<0||descuento.compareTo(subtotal)>=0)throw new IllegalArgumentException("Descuento inválido");
        var neto=subtotal.subtract(descuento);
        BigDecimal total,base,impuesto;
        if(t.isIncluido()){total=politicas.moneda(neto);base=politicas.moneda(total.divide(BigDecimal.ONE.add(t.getPorcentaje().divide(new BigDecimal("100"))),10,RoundingMode.HALF_UP));impuesto=total.subtract(base);}
        else{base=politicas.moneda(neto);impuesto=politicas.moneda(base.multiply(t.getPorcentaje()).divide(new BigDecimal("100")));
            total=base.add(impuesto);}
        if(total.signum()<=0)throw new NegocioException("El total debe ser positivo con la precisión configurada");return new Calculo(base,impuesto,total);
    }
    public static Calculo calcular(BigDecimal subtotal,BigDecimal descuento,BigDecimal porcentaje,boolean incluido){
        if(descuento.signum()<0||descuento.compareTo(subtotal)>=0)throw new IllegalArgumentException("Descuento debe ser menor que subtotal y no negativo");
        var neto=dinero(subtotal.subtract(descuento));var tasa=porcentaje.divide(new BigDecimal("100"));
        var base=incluido?neto.divide(BigDecimal.ONE.add(tasa),2,RoundingMode.HALF_UP):neto;
        var impuesto=incluido?neto.subtract(base):dinero(base.multiply(tasa));return new Calculo(base,impuesto,dinero(base.add(impuesto)));
    }
    public Venta anular(Long id,Motivo d){
        s.iniciar();var v=s.bloquear(Venta.class,id);if(v.getEstado()!=Venta.Estado.CONFIRMADA)throw new NegocioException("Venta ya anulada");
        if(CobrosService.devuelto(v).signum()>0)throw new NegocioException("Venta con devoluciones: devuelva las unidades restantes para conservar la trazabilidad");
        if(s.listar(Comprobante.class).stream().anyMatch(c->c.getVenta().getId().equals(id)&&!c.getEstado().equals("ANULADO_LOCAL")))throw new NegocioException("Anule primero el comprobante local asociado");
        for(var p:s.listar(PagoOperacion.class).stream().filter(x->x.getVenta()!=null&&x.getVenta().getId().equals(id)).toList())if(p.getCaja()!=null){var caja=cajaAbierta(p.getCaja().getId());if(caja.getSaldoEsperado().compareTo(p.getMonto())<0)throw new NegocioException("Caja sin efectivo suficiente para reversión");caja.setSaldoEsperado(caja.getSaldoEsperado().subtract(p.getMonto()));}
        for(var det:v.getDetalles().stream().sorted(Comparator.comparing(x->x.getProducto().getId())).toList())s.devolverProducto(s.producto(det.getProducto().getId()),det.getCantidad(),"VENTA:"+id,"Anulación venta #"+id);
        v.setEstado(Venta.Estado.ANULADA);v.setMotivoAnulacion(d.motivo());s.auditar("VENTAS","ANULAR",id,d.motivo());return v;
    }
    public Caja abrir(CajaEntrada d){
        s.iniciar(CAJERO);var suc=s.configuracion(d.sucursalId(),ConfiguracionOperativa.Tipo.SUCURSAL);var turno=s.configuracion(d.turnoId(),ConfiguracionOperativa.Tipo.TURNO);
        if(!turno.getSucursal().getId().equals(suc.getId()))throw new IllegalArgumentException("Turno de otra sucursal");String usuario=s.ctx.usuario().getUsername();
        if(s.listar(Caja.class).stream().anyMatch(c->c.getCierre()==null&&c.getUsuario().equals(usuario)))throw new NegocioException("Ya tiene una caja abierta");
        var c=new Caja();c.setSucursal(suc);c.setTurno(turno);c.setUsuario(usuario);c.setFondoInicial(d.fondoInicial());c.setSaldoEsperado(d.fondoInicial());s.nuevo(c);s.auditar("CAJA","ABRIR",c.getId(),"Fondo="+d.fondoInicial());return c;
    }
    private Caja cajaAbierta(Long id){var c=s.bloquear(Caja.class,id);if(c.getCierre()!=null)throw new NegocioException("Caja cerrada; no se modifica el cierre histórico");if(!s.ctx.admin()&&!c.getUsuario().equals(s.ctx.usuario().getUsername()))throw new org.springframework.security.access.AccessDeniedException("Caja de otro usuario");return c;}
    public MovimientoCaja movimiento(Long id,MovimientoCajaEntrada d){
        s.iniciar(CAJERO);var c=cajaAbierta(id);var nuevo=c.getSaldoEsperado().add(d.tipo()==MovimientoCaja.Tipo.INGRESO?d.monto():d.monto().negate());if(nuevo.signum()<0)throw new NegocioException("Efectivo insuficiente en caja");c.setSaldoEsperado(nuevo);
        var m=new MovimientoCaja();m.setCaja(c);m.setTipo(d.tipo());m.setMonto(d.monto());m.setMotivo(d.motivo());m.setUsuario(s.ctx.usuario().getUsername());s.nuevo(m);s.auditar("CAJA","MOVIMIENTO",id,d.tipo()+" "+d.monto()+": "+d.motivo());return m;
    }
    public Caja cerrar(Long id,CierreCaja d){s.iniciar(CAJERO);var c=cajaAbierta(id);var diferencia=d.saldoContado().subtract(c.getSaldoEsperado());if(diferencia.signum()!=0&&(d.observacion()==null||d.observacion().isBlank()))throw new IllegalArgumentException("Explique la diferencia de caja");c.setSaldoContado(d.saldoContado());c.setDiferencia(diferencia);c.setObservacion(d.observacion());c.setCierre(LocalDateTime.now());s.auditar("CAJA","CERRAR",id,"Diferencia="+diferencia);return c;}
}
