package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.*;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.*;

@Service @RequiredArgsConstructor @Transactional
public class EntregaService {
    private final OperacionSoporte s;
    private final PedidoRepository pedidos;
    private final UsuarioRepository usuarios;
    private final NotificacionesPedidoService notificaciones;
    public record Asignar(@NotNull Long pedidoId,@NotNull Long repartidorId,@NotBlank @Size(max=150) String ruta,@Size(max=500) String observaciones) {}
    public record Confirmar(@NotNull Entrega.Estado estado,@Size(max=150) String receptor,@NotBlank @Size(max=500) String resultado) {}
    public record Ficha(Long id,Long pedidoId,String cliente,String contacto,String direccion,LocalDateTime programada,Long ventaId,
                        Long repartidorId,String repartidor,String ruta,Entrega.Estado estado,String observaciones,String receptor,String resultado,LocalDateTime salida,LocalDateTime confirmada) {}
    @Transactional(readOnly=true) public List<Ficha> listar(){s.permiso(CAJERO,REPARTIDOR);return s.listar(Entrega.class).stream().filter(this::visible).map(this::ficha).toList();}
    @Transactional(readOnly=true) public Map<String,Object> opciones(){
        s.permiso(CAJERO,REPARTIDOR);if(s.ctx.usuario().getRol()==REPARTIDOR)return Map.of("repartidores",List.of(),"pedidos",List.of(),"puedeAsignar",false);
        var personal=usuarios.findByEmpresaIdAndRol(s.ctx.empresaId(),REPARTIDOR).stream().filter(Usuario::isActivo).map(u->Map.of("id",(Object)u.getId(),"nombre",u.getNombres()+" "+u.getApellidos())).toList();
        var pendientes=pedidos.findByEmpresaIdOrderByFechaCreacionDesc(s.ctx.empresaId()).stream().filter(p->p.getModalidad()==Pedido.Modalidad.DELIVERY&&p.getEstado()==Pedido.Estado.LISTO)
                .map(p->Map.of("id",(Object)p.getId(),"nombre","#"+p.getId()+" · "+p.getNombreCliente())).toList();return Map.of("repartidores",personal,"pedidos",pendientes,"puedeAsignar",true);
    }
    public Ficha asignar(Long id,Asignar d){
        s.iniciar(CAJERO);pedidos.bloquear(d.pedidoId(),s.ctx.empresaId()).orElseThrow(()->new NoSuchElementException("Pedido no encontrado"));var p=pedidos.buscarDetalle(d.pedidoId(),s.ctx.empresaId()).orElseThrow();
        if(p.getModalidad()!=Pedido.Modalidad.DELIVERY||p.getEstado()!=Pedido.Estado.LISTO)throw new NegocioException("El pedido de delivery debe estar LISTO");
        var u=usuarios.findById(d.repartidorId()).filter(x->x.isActivo()&&x.getRol()==REPARTIDOR&&x.getEmpresa()!=null&&x.getEmpresa().getId().equals(s.ctx.empresaId())).orElseThrow(()->new NegocioException("Seleccione un repartidor activo de la empresa"));
        var e=id==null?new Entrega():s.bloquear(Entrega.class,id);
        if(id!=null&&(e.getEstado()==Entrega.Estado.ENTREGADA||e.getEstado()==Entrega.Estado.EN_RUTA))throw new NegocioException("La entrega finalizada o en ruta no se reasigna");
        if(id!=null&&!e.getPedido().getId().equals(p.getId()))throw new NegocioException("La reasignación conserva el pedido");
        if(id==null&&s.listar(Entrega.class).stream().anyMatch(x->x.getPedido().getId().equals(p.getId())))throw new NegocioException("Pedido ya asignado: edite la entrega existente");
        e.setPedido(p);e.setRepartidor(u);e.setRuta(d.ruta().trim());e.setObservaciones(d.observaciones());e.setEstado(Entrega.Estado.ASIGNADA);e.setAsignadoPor(s.ctx.usuario().getUsername());if(id==null)s.nuevo(e);
        s.auditar("DELIVERY","ASIGNAR",e.getId(),"Pedido #"+p.getId()+", repartidor="+u.getUsername());notificaciones.cambio(p,"Entrega asignada");return ficha(e);
    }
    public Ficha confirmar(Long id,Confirmar d){
        s.iniciar(CAJERO,REPARTIDOR);var e=s.bloquear(Entrega.class,id);if(!visible(e))throw new NoSuchElementException("Entrega no encontrada");
        if(e.getPedido().getEstado()!=Pedido.Estado.LISTO)throw new NegocioException("Pedido no disponible para entrega");
        if(d.estado()==Entrega.Estado.EN_RUTA){if(e.getEstado()!=Entrega.Estado.ASIGNADA)throw new NegocioException("Solo puede iniciar una entrega asignada");e.setSalida(LocalDateTime.now());}
        else if(d.estado()==Entrega.Estado.ENTREGADA||d.estado()==Entrega.Estado.FALLIDA){
            if(e.getEstado()!=Entrega.Estado.EN_RUTA)throw new NegocioException("Primero registre la salida EN_RUTA");
            if(d.estado()==Entrega.Estado.ENTREGADA){if(d.receptor()==null||d.receptor().isBlank())throw new NegocioException("Indique quién recibió el pedido");
                if(e.getPedido().getVenta()==null)throw new NegocioException("El cajero debe facturar el pedido antes de confirmar la entrega");
                e.getPedido().setEstado(Pedido.Estado.ENTREGADO);}
            e.setConfirmada(LocalDateTime.now());
        }else throw new NegocioException("Resultado permitido: EN_RUTA, ENTREGADA o FALLIDA");
        e.setEstado(d.estado());e.setResultado(d.resultado());e.setReceptor(d.receptor());s.auditar("DELIVERY","ESTADO",id,d.estado()+": "+d.resultado());notificaciones.cambio(e.getPedido(),"Reparto: "+d.estado());return ficha(e);
    }
    public void cancelar(Long id,String motivo){s.iniciar(CAJERO);var e=s.bloquear(Entrega.class,id);if(e.getEstado()==Entrega.Estado.ENTREGADA||e.getEstado()==Entrega.Estado.EN_RUTA)throw new NegocioException("Solo se cancela una entrega antes de salir o después de un intento fallido");e.setEstado(Entrega.Estado.CANCELADA);e.setResultado(motivo);s.auditar("DELIVERY","CANCELAR",id,motivo);}
    private boolean visible(Entrega e){return s.ctx.usuario().getRol()!=REPARTIDOR||e.getRepartidor().getId().equals(s.ctx.usuario().getId());}
    private Ficha ficha(Entrega e){var p=e.getPedido();return new Ficha(e.getId(),p.getId(),p.getNombreCliente(),p.getContacto(),p.getDireccionEntrega(),p.getFechaEntrega(),p.getVentaId(),e.getRepartidor().getId(),e.getRepartidor().getNombres(),e.getRuta(),e.getEstado(),e.getObservaciones(),e.getReceptor(),e.getResultado(),e.getSalida(),e.getConfirmada());}
}
