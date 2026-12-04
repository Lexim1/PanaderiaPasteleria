package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.exception.NegocioException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.*;
import static com.panaderia.service.OperacionSoporte.dinero;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class FinanzasService {
    private final OperacionSoporte s;
    private final CobrosService cobros;
    public record Cuenta(Long ventaId,Long clienteId,String cliente,String documento,LocalDateTime fecha,LocalDate vencimiento,
                         BigDecimal total,BigDecimal devuelto,BigDecimal pagado,BigDecimal saldo,boolean vencida) {}
    public record GastoEntrada(@NotNull @PastOrPresent LocalDate fecha,@NotBlank @Size(max=255) String descripcion,
                              @NotBlank @Size(max=80) String categoria,@NotNull @Valid PagoEntrada pago) {}
    public record CorreccionGasto(@NotBlank @Size(max=255) String descripcion,@NotBlank @Size(max=80) String categoria) {}
    public record Conciliacion(@NotBlank @Pattern(regexp="CONFIRMADO|OBSERVADO") String estado,@NotBlank @Size(max=500) String observacion) {}
    public record LineaDevolucion(@NotNull Long productoId,@Positive int cantidad) {}
    public record Devolver(@NotBlank @Size(max=255) String motivo,@NotNull DevolucionVenta.Destino destino,
                           @NotEmpty @Size(max=100) List<@NotNull @Valid LineaDevolucion> items,Long medioId,Long cajaId,@Size(max=255) String referencia) {}
    public List<Cuenta> cuentas(){
        s.permiso(CAJERO);return s.listar(Venta.class).stream().filter(v->v.isCredito()&&v.getEstado()==Venta.Estado.CONFIRMADA).map(v->
                new Cuenta(v.getId(),v.getCliente().getId(),v.getCliente().getNombre(),v.getCliente().getDocumento(),v.getCreado(),v.getVencimiento(),
                        v.getTotal(),CobrosService.devuelto(v),v.getPagado(),CobrosService.saldo(v),v.getVencimiento()!=null&&v.getVencimiento().isBefore(LocalDate.now())&&CobrosService.saldo(v).signum()>0)).toList();
    }
    @Transactional public PagoOperacion abonar(Long id,PagoEntrada d){
        s.iniciar(CAJERO);var v=s.bloquear(Venta.class,id);
        if(v.getEstado()!=Venta.Estado.CONFIRMADA||!v.isCredito())throw new NegocioException("Seleccione una venta vigente al crédito");
        if(d.monto().compareTo(CobrosService.saldo(v))>0)throw new NegocioException("El abono supera el saldo pendiente: "+CobrosService.saldo(v));
        var pago=cobros.pagoVenta(v,d);v.setPagado(v.getPagado().add(pago.getMonto()));s.auditar("VENTAS","ABONO",id,"Monto="+d.monto()+", saldo="+CobrosService.saldo(v));return pago;
    }
    public List<Gasto> gastos(){s.permiso();return s.listar(Gasto.class);}
    @Transactional public Gasto registrarGasto(GastoEntrada d){
        s.iniciar();var medio=cobros.medio(d.pago());var g=new Gasto();g.setFecha(d.fecha());g.setDescripcion(d.descripcion().trim());g.setCategoria(d.categoria().trim());
        g.setMonto(d.pago().monto());g.setMedio(medio);g.setReferencia(d.pago().referencia());g.setUsuario(s.ctx.usuario().getUsername());
        g.setCaja(cobros.afectar(d.pago(),medio,null,false));s.nuevo(g);s.auditar("CAJA","REGISTRAR_GASTO",g.getId(),g.getCategoria()+": "+g.getMonto());return g;
    }
    @Transactional public Gasto editarGasto(Long id,CorreccionGasto d){s.iniciar();var g=s.bloquear(Gasto.class,id);s.activo(g);var anterior=g.getDescripcion()+" / "+g.getCategoria();g.setDescripcion(d.descripcion());g.setCategoria(d.categoria());s.auditar("CAJA","CORREGIR_GASTO",id,anterior+" -> "+d);return g;}
    @Transactional public void anularGasto(Long id,Motivo d){
        s.iniciar();var g=s.bloquear(Gasto.class,id);s.activo(g);
        if(g.getCaja()!=null){var caja=cobros.caja(g.getCaja().getId(),null);caja.setSaldoEsperado(caja.getSaldoEsperado().add(g.getMonto()));}
        g.setActivo(false);g.setMotivoAnulacion(d.motivo());s.auditar("CAJA","ANULAR_GASTO",id,d.motivo());
    }
    public List<Map<String,Object>> digitales(){
        s.permiso();return s.listar(PagoOperacion.class).stream().filter(p->!"EFECTIVO".equalsIgnoreCase(p.getMedio().getClase())).map(p->{
            Map<String,Object> m=new LinkedHashMap<>();m.put("id",p.getId());m.put("fecha",p.getCreado());m.put("medio",p.getMedio().getNombre());m.put("monto",p.getMonto());m.put("referencia",p.getReferencia());
            m.put("ventaId",p.getVenta()==null?null:p.getVenta().getId());m.put("compraId",p.getCompra()==null?null:p.getCompra().getId());m.put("estado",Objects.requireNonNullElse(p.getConciliacion(),"PENDIENTE"));m.put("observacion",p.getObservacionConciliacion());m.put("usuario",p.getUsuario());return m;}).toList();
    }
    @Transactional public PagoOperacion conciliar(Long id,Conciliacion d){
        s.iniciar();var p=s.bloquear(PagoOperacion.class,id);
        if("EFECTIVO".equalsIgnoreCase(p.getMedio().getClase()))throw new NegocioException("El efectivo se verifica en el cierre de caja");
        if(p.getReferencia()==null||p.getReferencia().isBlank())throw new NegocioException("El pago requiere referencia antes de confirmarlo");
        if(d.estado().equals(p.getConciliacion()))throw new NegocioException("El pago ya tiene este estado de conciliación");
        p.setConciliacion(d.estado());p.setConciliadoPor(s.ctx.usuario().getUsername());p.setConciliadoEn(LocalDateTime.now());p.setObservacionConciliacion(d.observacion());
        s.auditar("CAJA","CONCILIAR_PAGO",id,d.estado()+": "+d.observacion());return p;
    }
    public List<DevolucionVenta> devoluciones(){s.permiso(CAJERO);return s.listar(DevolucionVenta.class);}
    public List<NotaCredito> notas(){s.permiso(CAJERO);return s.listar(NotaCredito.class);}
    @Transactional public DevolucionVenta devolver(Long ventaId,Devolver d){
        s.iniciar();var v=s.bloquear(Venta.class,ventaId);
        if(v.getEstado()!=Venta.Estado.CONFIRMADA)throw new NegocioException("Venta anulada");
        var previas=s.listar(DevolucionVenta.class).stream().filter(x->x.getVenta().getId().equals(ventaId)).toList();
        Map<Long,Integer> devueltas=new HashMap<>();for(var previa:previas)for(var linea:previa.getDetalles())devueltas.merge(linea.getProducto().getId(),linea.getCantidad(),Integer::sum);
        var r=new DevolucionVenta();r.setVenta(v);r.setMotivo(d.motivo());r.setDestino(d.destino());r.setUsuario(s.ctx.usuario().getUsername());r.setReferencia(d.referencia());
        BigDecimal baseDevuelta=BigDecimal.ZERO;var vistos=new HashSet<Long>();
        for(var item:d.items()){
            if(!vistos.add(item.productoId()))throw new IllegalArgumentException("Agrupe cantidades del mismo producto");
            var original=v.getDetalles().stream().filter(x->x.getProducto().getId().equals(item.productoId())).findFirst().orElseThrow(()->new NegocioException("Producto ajeno a la venta"));
            int previa=devueltas.getOrDefault(item.productoId(),0);
            if(item.cantidad()>original.getCantidad()-previa)throw new NegocioException("Cantidad superior a las unidades pendientes de devolución");
            var detalle=new DetalleDevolucion();detalle.setEmpresa(v.getEmpresa());detalle.setDevolucion(r);detalle.setProducto(original.getProducto());detalle.setCantidad(item.cantidad());r.getDetalles().add(detalle);
            baseDevuelta=baseDevuelta.add(original.getPrecioUnitario().multiply(BigDecimal.valueOf(item.cantidad())));
            if(d.destino()==DevolucionVenta.Destino.REINTEGRO){var p=s.producto(item.productoId());s.devolverParcialProducto(p,item.cantidad(),previa,"VENTA:"+ventaId,"Devolución de venta #"+ventaId+": "+d.motivo());}
            devueltas.merge(item.productoId(),item.cantidad(),Integer::sum);
        }
        boolean completa=v.getDetalles().stream().allMatch(x->devueltas.getOrDefault(x.getProducto().getId(),0)==x.getCantidad());
        var importe=completa?v.getTotal().subtract(CobrosService.devuelto(v)):dinero(v.getTotal().multiply(baseDevuelta).divide(v.getSubtotal(),8,RoundingMode.HALF_UP));
        importe=importe.min(v.getTotal().subtract(CobrosService.devuelto(v)));
        if(importe.signum()<=0)throw new NegocioException("No existe importe pendiente de devolver");
        var reembolso=importe.subtract(CobrosService.saldo(v)).max(BigDecimal.ZERO);r.setImporte(importe);r.setReembolsado(reembolso);
        if(reembolso.signum()>0){
            if(d.medioId()==null)throw new NegocioException("Seleccione el medio para reembolsar "+reembolso);
            var pago=new PagoEntrada(d.medioId(),reembolso,d.referencia(),d.cajaId());var medio=cobros.medio(pago);r.setMedio(medio);r.setCaja(cobros.afectar(pago,medio,v.getSucursal().getId(),false));
        }
        v.setDevuelto(CobrosService.devuelto(v).add(importe));v.setPagado(v.getPagado().subtract(reembolso));s.nuevo(r);
        s.listar(Comprobante.class).stream().filter(c->c.getVenta().getId().equals(ventaId)&&"EMITIDO_LOCAL".equals(c.getEstado())).findFirst().ifPresent(c->{
            var n=new NotaCredito();n.setComprobante(c);n.setDevolucion(r);n.setImporte(r.getImporte());n.setMotivo(d.motivo());n.setUsuario(s.ctx.usuario().getUsername());s.nuevo(n);});
        s.auditar("VENTAS","DEVOLUCION",ventaId,"Devolución #"+r.getId()+", importe="+importe+", reembolso="+reembolso+", destino="+d.destino());return r;
    }
    public Map<String,Object> libro(LocalDate desde,LocalDate hasta){
        s.permiso();if(desde==null||hasta==null||hasta.isBefore(desde)||hasta.isAfter(desde.plusYears(2)))throw new IllegalArgumentException("Seleccione un rango de hasta dos años");
        var movimientos=new ArrayList<Map<String,Object>>();
        for(var v:s.listar(Venta.class))if(v.getEstado()==Venta.Estado.CONFIRMADA&&enRango(v.getCreado().toLocalDate(),desde,hasta))movimientos.add(fila(v.getCreado().toLocalDate(),"Venta #"+v.getId(),BigDecimal.ZERO,v.getTotal()));
        for(var r:s.listar(DevolucionVenta.class))if(enRango(r.getCreado().toLocalDate(),desde,hasta))movimientos.add(fila(r.getCreado().toLocalDate(),"Devolución #"+r.getId()+" · venta #"+r.getVenta().getId(),r.getImporte(),BigDecimal.ZERO));
        for(var g:s.listar(Gasto.class))if(g.isActivo()&&enRango(g.getFecha(),desde,hasta))movimientos.add(fila(g.getFecha(),g.getCategoria()+" · "+g.getDescripcion(),g.getMonto(),BigDecimal.ZERO));
        movimientos.sort(Comparator.comparing(m->(LocalDate)m.get("fecha")));
        var debe=movimientos.stream().map(m->(BigDecimal)m.get("debe")).reduce(BigDecimal.ZERO,BigDecimal::add);var haber=movimientos.stream().map(m->(BigDecimal)m.get("haber")).reduce(BigDecimal.ZERO,BigDecimal::add);
        return Map.of("desde",desde,"hasta",hasta,"movimientos",movimientos,"gastosYDevoluciones",debe,"ventasBrutas",haber,"resultado",haber.subtract(debe),"descripcion","Registro gerencial de ventas, devoluciones y gastos operativos. No sustituye la contabilidad tributaria.");
    }
    private static boolean enRango(LocalDate d,LocalDate desde,LocalDate hasta){return !d.isBefore(desde)&&!d.isAfter(hasta);}
    private static Map<String,Object> fila(LocalDate fecha,String concepto,BigDecimal debe,BigDecimal haber){return Map.of("fecha",fecha,"concepto",concepto,"debe",debe,"haber",haber);}
}
