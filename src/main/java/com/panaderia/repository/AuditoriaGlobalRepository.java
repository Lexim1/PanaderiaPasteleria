package com.panaderia.repository;

import com.panaderia.domain.AuditoriaGlobal;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.*;

public interface AuditoriaGlobalRepository extends JpaRepository<AuditoriaGlobal, Long> {
    @Query("""
        select a from AuditoriaGlobal a
        where (:empresaId is null or a.empresaId=:empresaId)
          and (:categoria is null or a.categoria=:categoria)
          and (:accion is null or a.accion=:accion)
          and a.creado>=:desde and a.creado<:hasta
        order by a.id desc""")
    List<AuditoriaGlobal> buscar(@Param("empresaId") Long empresaId, @Param("categoria") String categoria, @Param("accion") String accion,
                                 @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta, Pageable pagina);
}
