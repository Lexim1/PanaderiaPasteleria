package com.panaderia.service;

import com.panaderia.domain.NotificacionCorreo;
import com.panaderia.repository.NotificacionCorreoRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Canal de correo. El proyecto no incluye cliente SMTP (no se agregan dependencias): en modo "consola" el mensaje se escribe
 * en el registro de la aplicación, que hace de bandeja de salida de desarrollo. En BD solo queda destino, asunto y estado:
 * nunca el cuerpo, porque puede contener códigos de un solo uso.
 */
@Service @RequiredArgsConstructor
public class ServicioCorreo {
    private static final Logger log = LoggerFactory.getLogger("CORREO");
    private final NotificacionCorreoRepository notificaciones;

    @Transactional
    public void enviar(String destino, String asunto, String cuerpo) {
        log.info("[CORREO SIMULADO] para={} asunto=\"{}\"\n{}", destino, asunto, cuerpo);
        var n = new NotificacionCorreo();
        n.setDestino(destino);
        n.setAsunto(asunto);
        n.setEstado("SIMULADO");
        notificaciones.save(n);
    }
}
