package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.PedidoRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.*;

@Service @RequiredArgsConstructor @Transactional
public class OperacionesPedidoService {
    private final OperacionSoporte s;
    private final PedidoRepository pedidos;
    private final PedidoService servicio;
    private final VentaService ventas;
    private final CobrosService cobros;
    private final NotificacionesPedidoService notificaciones;
    public record Reembolso(@NotBlank @Size(max=255) String motivo,@NotNull @Valid PagoEntrada pago) {}
    public record CobroPedido(@NotNull Long clienteId,@Valid PagoEntrada pago,Boolean credito,LocalDate vencimiento) {}
    private Pedido pedido(Long id){pedidos.bloquear(id,s.ctx.empresaId()).orElseThrow(()->new NoSuchElementException("Pedido no encontrado"));return pedidos.buscarDetalle(id,s.ctx.empresaId()).orElseThrow();}
    public AnticipoPedido reembolsar(Long id,Reembolso d){
        s.iniciar();var p=pedido(id);
        if(p.getVenta()!=null)throw new NegocioException("El anticipo ya se aplicó a la venta; utilice devolución de venta");
        if(d.pago().monto().compareTo(p.getAnticipo())>0)throw new NegocioException("El reembolso supera el anticipo disponible");
        var medio=cobros.medio(d.pago());var a=new AnticipoPedido();a.setPedido(p);a.setMedio(medio);a.setMonto(d.pago().monto());a.setReferencia(d.pago().referencia());a.setReembolso(true);
        a.setCaja(cobros.afectar(d.pago(),medio,p.getSucursal()==null?null:p.getSucursal().getId(),false));a.setUsuario(s.ctx.usuario().getUsername());s.nuevo(a);
        p.setAnticipo(p.getAnticipo().subtract(a.getMonto()));s.auditar("PEDIDOS","REEMBOLSAR_ANTICIPO",id,d.motivo()+"; monto="+a.getMonto());notificaciones.cambio(p,"Reembolso registrado: "+a.getMonto());return a;
    }
    public Venta cobrar(Long id,CobroPedido d){
        s.iniciar(CAJERO);var p=pedido(id);
        if(p.getVenta()!=null)throw new NegocioException("Pedido ya facturado en venta #"+p.getVenta().getId());
        if(p.getEstado()!=Pedido.Estado.LISTO)throw new NegocioException("El pedido debe estar LISTO antes de facturarlo");
        if(p.getSucursal()==null)throw new NegocioException("Configure la sucursal del pedido");
        servicio.liberarParaVenta(p);
        var items=p.getDetalles().stream().map(i->new VentaItem(i.getProducto().getId(),i.getCantidad())).toList();
        var v=ventas.crear(new VentaEntrada(d.clienteId(),p.getSucursal().getId(),items,BigDecimal.ZERO,null,null,true,
                d.vencimiento()==null?LocalDate.now():d.vencimiento(),null),p.getAlmacen()==null?null:p.getAlmacen().getId());
        if(p.getAnticipo().compareTo(v.getTotal())>0)throw new NegocioException("El anticipo supera el precio vigente. Reembolse el excedente antes de facturar");
        BigDecimal pendiente=p.getAnticipo();
        for(var a:s.listar(AnticipoPedido.class).stream().filter(a->a.getPedido().getId().equals(id)&&!a.isReembolso()&&!a.isAplicadoVenta()).sorted(Comparator.comparing(AnticipoPedido::getId)).toList()){
            if(pendiente.signum()==0)break;var monto=a.getMonto().min(pendiente);var pago=new PagoOperacion();pago.setVenta(v);pago.setMedio(a.getMedio());pago.setMonto(monto);pago.setCaja(a.getCaja());pago.setReferencia(a.getReferencia());pago.setUsuario(a.getUsuario());
            pago.setConciliacion("EFECTIVO".equalsIgnoreCase(a.getMedio().getClase())?"NO_APLICA":"PENDIENTE");s.nuevo(pago);a.setAplicadoVenta(true);pendiente=pendiente.subtract(monto);
        }
        if(pendiente.signum()!=0)throw new NegocioException("El historial de anticipos no coincide con el saldo del pedido");
        v.setPagado(p.getAnticipo());
        if(d.pago()!=null){if(d.pago().monto().compareTo(CobrosService.saldo(v))>0)throw new NegocioException("El pago supera el saldo después del anticipo");var pago=cobros.pagoVenta(v,d.pago());v.setPagado(v.getPagado().add(pago.getMonto()));}
        if(!Boolean.TRUE.equals(d.credito())&&CobrosService.saldo(v).signum()>0)throw new NegocioException("Falta pagar "+CobrosService.saldo(v)+" o autorizar crédito con vencimiento");
        if(Boolean.TRUE.equals(d.credito())&&CobrosService.saldo(v).signum()>0&&(d.vencimiento()==null||d.vencimiento().isBefore(LocalDate.now())))throw new NegocioException("El crédito requiere un vencimiento vigente");
        v.setCredito(CobrosService.saldo(v).signum()>0);v.setVencimiento(v.isCredito()?d.vencimiento():null);p.setVenta(v);
        if(p.getModalidad()!=Pedido.Modalidad.DELIVERY)servicio.cambiarEstado(id,Pedido.Estado.ENTREGADO);
        s.auditar("PEDIDOS","FACTURAR",id,"Venta #"+v.getId()+", anticipos aplicados="+p.getAnticipo());notificaciones.cambio(p,"Facturado en venta #"+v.getId());return v;
    }
}
