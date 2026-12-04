package com.panaderia.service;
import com.panaderia.repository.NotificacionPedidoRepository;
import com.panaderia.domain.Modulo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

/** La alerta se procesa tras el commit del pedido. Un fallo de SMTP no revierte una venta o producción. */
@Service @RequiredArgsConstructor
public class CorreoAlertasService {
    private final NotificacionPedidoRepository registros;
    private final ServicioCorreo correo;
    private final ModulosService modulos;
    @Transactional public void procesar(Long id){
        var n=registros.bloquear(id).orElse(null);var ahora=LocalDateTime.now();
        if(n==null||!"PENDIENTE".equals(n.getCorreoEstado())||n.getCorreoProximoIntento()==null||n.getCorreoProximoIntento().isAfter(ahora))return;
        if(!n.getEmpresa().isEstado()||!modulos.habilitado(n.getEmpresa().getId(),Modulo.PEDIDOS)){n.setCorreoEstado("CANCELADO");return;}
        var resultado=correo.enviar(n.getContacto(),"Estado de su pedido · "+n.getEmpresa().getNombreComercial(),n.getEmpresa().getRazonSocial()+"\n\n"+n.getMensaje()+"\n\nEste aviso corresponde exclusivamente a este negocio.");
        n.setCorreoIntentos(n.getCorreoIntentos()+1);
        if(resultado==ServicioCorreo.Resultado.ACEPTADO_SMTP){n.setCorreoEstado("ACEPTADO_SMTP");n.setCorreoAceptadoEn(ahora);}
        else if(resultado==ServicioCorreo.Resultado.SIMULADO)n.setCorreoEstado("SIMULADO");
        else if(n.getCorreoIntentos()>=5)n.setCorreoEstado("FALLIDO");
        else n.setCorreoProximoIntento(ahora.plusMinutes(1L << (n.getCorreoIntentos()-1)));
    }
}
