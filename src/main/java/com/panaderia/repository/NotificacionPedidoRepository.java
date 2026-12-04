package com.panaderia.repository;
import com.panaderia.domain.NotificacionPedido;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Pageable;
import java.time.LocalDateTime;
import java.util.*;

/** Consultas globales exclusivamente para el trabajador interno de correo. */
public interface NotificacionPedidoRepository extends JpaRepository<NotificacionPedido,Long>{
    @Query("select n.id from NotificacionPedido n where n.correoEstado='PENDIENTE' and n.correoProximoIntento<=:ahora and n.empresa.estado=true order by n.id")
    List<Long> pendientes(LocalDateTime ahora,Pageable limite);
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from NotificacionPedido n where n.id=:id")
    Optional<NotificacionPedido> bloquear(Long id);
}
