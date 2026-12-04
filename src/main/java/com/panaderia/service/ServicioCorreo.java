package com.panaderia.service;

import com.panaderia.domain.NotificacionCorreo;
import com.panaderia.repository.NotificacionCorreoRepository;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;
import org.slf4j.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.mail.javamail.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Arrays;

/** No persiste ni registra el cuerpo de los mensajes de seguridad. */
@Service @RequiredArgsConstructor
public class ServicioCorreo {
    public enum Resultado { SIMULADO, ACEPTADO_SMTP, FALLIDO }
    private static final Logger log=LoggerFactory.getLogger("CORREO");
    private final NotificacionCorreoRepository notificaciones;
    private final ObjectProvider<JavaMailSender> remitentes;
    private final Environment entorno;
    @Value("${app.correo.modo:SIMULADO}") private String modo;
    @Value("${app.correo.remitente:}") private String remitente;
    @Value("${app.correo.nombre:Plataforma de panaderias}") private String nombre;

    public boolean smtp(){return "SMTP".equalsIgnoreCase(modo);}
    public boolean permiteCodigoDemo(boolean solicitado){
        return solicitado&&!smtp()&&"SIMULADO".equalsIgnoreCase(modo)&&Arrays.asList(entorno.getActiveProfiles()).contains("local");
    }
    public static boolean direccionValida(String valor){
        if(valor==null||valor.contains("\r")||valor.contains("\n"))return false;
        try{var a=new InternetAddress(valor,true);a.validate();return a.getPersonal()==null&&a.getAddress().contains("@")&&valor.equals(a.getAddress());}
        catch(Exception e){return false;}
    }
    @Transactional
    public Resultado enviar(String destino,String asunto,String cuerpo){
        Resultado resultado=Resultado.FALLIDO;
        if("SIMULADO".equalsIgnoreCase(modo))resultado=Resultado.SIMULADO;
        else if(smtp()&&direccionValida(destino)&&direccionValida(remitente)){
            try{
                var sender=remitentes.getIfAvailable();
                if(sender==null)throw new IllegalStateException("SMTP no configurado");
                var mensaje=sender.createMimeMessage();
                var helper=new MimeMessageHelper(mensaje,false,"UTF-8");
                helper.setFrom(remitente,nombre);helper.setTo(destino);helper.setSubject(asunto);helper.setText(cuerpo,false);
                sender.send(mensaje);resultado=Resultado.ACEPTADO_SMTP;
            }catch(Exception e){
                // No imprimir la excepción del proveedor: puede incluir destinatarios, cuerpos o credenciales.
                log.warn("No se pudo enviar un correo mediante SMTP. Revise la configuración del remitente.");
            }
        }
        var n=new NotificacionCorreo();n.setDestino(destino);n.setAsunto(asunto);n.setEstado(resultado.name());notificaciones.save(n);
        return resultado;
    }
}

