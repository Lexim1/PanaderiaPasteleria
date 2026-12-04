package com.panaderia.service;
import com.panaderia.domain.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import static com.panaderia.domain.Usuario.Rol.CAJERO;

/** Bandeja local trazable. No declara un envío a correo o WhatsApp que no ocurrió. */
@Service @RequiredArgsConstructor @Transactional
public class NotificacionesPedidoService {
    private final OperacionSoporte s;
    private final PoliticaService politicas;
    @org.springframework.beans.factory.annotation.Value("${app.correo.alertas:false}") private boolean enviarCorreo;
    public void cambio(Pedido p,String evento){
        if(!politicas.actual().isNotificarPedidos()||p.getContacto()==null||p.getContacto().isBlank())return;
        var n=new NotificacionPedido();n.setPedido(p);n.setContacto(p.getContacto());n.setMensaje("Pedido #"+p.getId()+" · "+p.getNombreCliente()+": "+evento);
        if(enviarCorreo&&ServicioCorreo.direccionValida(p.getContacto())){n.setCorreoEstado("PENDIENTE");n.setCorreoProximoIntento(java.time.LocalDateTime.now());}
        s.nuevo(n);
    }
    public record Aviso(Long id,Long pedidoId,String cliente,String contacto,String mensaje,java.time.LocalDateTime creado,boolean leida,String canal,String estado,String correoEstado,int correoIntentos,java.time.LocalDateTime correoAceptadoEn){}
    @Transactional(readOnly=true) public List<Aviso> listar(){s.permiso(CAJERO);return s.listar(NotificacionPedido.class).stream().map(n->new Aviso(n.getId(),n.getPedido().getId(),n.getPedido().getNombreCliente(),n.getContacto(),n.getMensaje(),n.getCreado(),n.isLeida(),n.getCanal(),n.getEstado(),n.getCorreoEstado(),n.getCorreoIntentos(),n.getCorreoAceptadoEn())).toList();}
    public void leida(Long id){s.iniciar(CAJERO);s.bloquear(NotificacionPedido.class,id).setLeida(true);}
}
