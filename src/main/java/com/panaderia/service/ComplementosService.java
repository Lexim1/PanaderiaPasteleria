package com.panaderia.service;
import com.panaderia.domain.*;import com.panaderia.dto.OperacionDto.*;import com.panaderia.dto.PedidoRespuesta;import com.panaderia.repository.PedidoRepository;import com.panaderia.exception.NegocioException;
import jakarta.validation.constraints.*;import lombok.RequiredArgsConstructor;import org.springframework.stereotype.Service;import org.springframework.transaction.annotation.Transactional;
import java.math.*;import java.time.*;import java.util.*;import static com.panaderia.domain.Usuario.Rol.*;

@Service @RequiredArgsConstructor @Transactional
public class ComplementosService {
 private final OperacionSoporte s;private final PedidoRepository pedidos;private final PedidoService pedidoService;
 private final CobrosService cobros;private final NotificacionesPedidoService notificaciones;
 public PedidoRespuesta cancelar(Long id,Motivo d){s.iniciar();var p=pedido(id);if(p.getAnticipo()!=null&&p.getAnticipo().signum()>0)throw new NegocioException("El pedido tiene anticipos pendientes. Registre primero su reembolso en Encargos y anticipos antes de cancelarlo");pedidoService.cambiarEstado(id,Pedido.Estado.CANCELADO);p.setMotivoReprogramacion(d.motivo());s.auditar("PEDIDOS","CANCELAR",id,d.motivo());return PedidoRespuesta.desde(p);}
 public record ProductoConfiguracion(@NotNull Producto.Tipo tipo,@PositiveOrZero Integer vidaUtilDias,@NotNull @Positive @Digits(integer=9,fraction=2) BigDecimal precio,@NotBlank String motivo){}
 public record Programacion(@NotNull @Future LocalDateTime fechaEntrega,@NotBlank String motivo){}
 public Producto configurar(Long id,ProductoConfiguracion d){s.iniciar();var p=s.producto(id);var h=new HistorialPrecio();h.setProducto(p);h.setAnterior(p.getPrecio());h.setNuevo(d.precio());h.setMotivo(d.motivo());h.setUsuario(s.ctx.usuario().getUsername());s.nuevo(h);p.setTipo(d.tipo());p.setVidaUtilDias(d.vidaUtilDias());p.setPrecio(d.precio());s.auditar("PRODUCTOS","CONFIGURAR",id,"Precio "+h.getAnterior()+" -> "+h.getNuevo()+"; "+d.motivo());return p;}
 public PedidoRespuesta reprogramar(Long id,Programacion d){s.iniciar(CAJERO);var p=pedido(id);if(p.getEstado()==Pedido.Estado.ENTREGADO||p.getEstado()==Pedido.Estado.CANCELADO)throw new NegocioException("Pedido cerrado");var anterior=p.getFechaEntrega();p.setFechaEntrega(d.fechaEntrega());p.setMotivoReprogramacion(d.motivo());s.auditar("PEDIDOS","REPROGRAMAR",id,anterior+" -> "+d.fechaEntrega()+": "+d.motivo());return PedidoRespuesta.desde(p);}
 public AnticipoPedido anticipo(Long id,PagoEntrada d){
  s.iniciar(CAJERO);var p=pedido(id);
  if(p.getEstado()==Pedido.Estado.CANCELADO||p.getEstado()==Pedido.Estado.ENTREGADO||p.getVenta()!=null)throw new NegocioException("Pedido cerrado o facturado; abone a la venta cuando corresponda");
  var acumulado=Optional.ofNullable(p.getAnticipo()).orElse(BigDecimal.ZERO);
  if(d.monto().compareTo(p.getTotal().subtract(acumulado))>0)throw new NegocioException("Anticipo supera saldo del pedido");
  var medio=cobros.medio(d);var a=new AnticipoPedido();a.setPedido(p);a.setMedio(medio);a.setMonto(d.monto());a.setReferencia(d.referencia());
  a.setCaja(cobros.afectar(d,medio,p.getSucursal()==null?null:p.getSucursal().getId(),true));a.setUsuario(s.ctx.usuario().getUsername());s.nuevo(a);
  p.setAnticipo(acumulado.add(d.monto()));s.auditar("PEDIDOS","ANTICIPO",id,"Monto="+d.monto());notificaciones.cambio(p,"Anticipo recibido: "+d.monto());return a;
 }
 private Pedido pedido(Long id){pedidos.bloquear(id,s.ctx.empresaId()).orElseThrow(()->new NoSuchElementException("Pedido no encontrado"));return pedidos.buscarDetalle(id,s.ctx.empresaId()).orElseThrow();}
}
