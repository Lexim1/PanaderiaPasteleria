package com.panaderia.service;
import com.panaderia.repository.NotificacionPedidoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.LocalDateTime;
import org.springframework.data.domain.PageRequest;

@Component @RequiredArgsConstructor @ConditionalOnProperty(name="app.correo.alertas",havingValue="true")
public class CorreoAlertasJob {
    private final NotificacionPedidoRepository registros;
    private final CorreoAlertasService servicio;
    @Scheduled(fixedDelayString="${app.correo.intervalo-ms:10000}") public void enviarPendientes(){
        for(Long id:registros.pendientes(LocalDateTime.now(),PageRequest.of(0,5)))try{servicio.procesar(id);}catch(RuntimeException e){/* El registro permanece pendiente y se reevalúa en la próxima ejecución. */}
    }
}
