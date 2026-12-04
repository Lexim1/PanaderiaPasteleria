package com.panaderia.repository;

import com.panaderia.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.*;

public interface TokenSeguridadRepository extends JpaRepository<TokenSeguridad, Long> {
    /** Último código vigente (no usado) de un usuario para un propósito. */
    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<TokenSeguridad> findFirstByUsuarioIdAndTipoAndUsadoFalseOrderByIdDesc(Long usuarioId, TokenSeguridad.Tipo tipo);

    /** Para limitar cuántos códigos se pueden pedir por hora. */
    long countByUsuarioIdAndTipoAndCreadoAfter(Long usuarioId, TokenSeguridad.Tipo tipo, LocalDateTime desde);

    /** Al emitir un código nuevo se invalidan los anteriores: solo el último sirve. */
    @Modifying(flushAutomatically = true)
    @Query("update TokenSeguridad t set t.usado=true where t.usuario.id=:usuarioId and t.tipo=:tipo and t.usado=false")
    int invalidar(@Param("usuarioId") Long usuarioId, @Param("tipo") TokenSeguridad.Tipo tipo);
}
