package com.panaderia.repository;

import com.panaderia.domain.AccesoUsuario;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.*;

public interface AccesoUsuarioRepository extends JpaRepository<AccesoUsuario, Long> {
    @Query("""
        select a from AccesoUsuario a
        where a.empresa.id=:empresaId
          and (:usuario is null or a.usuario=:usuario)
          and (:evento is null or a.evento=:evento)
          and a.creado>=:desde and a.creado<:hasta
        order by a.id desc""")
    List<AccesoUsuario> buscar(@Param("empresaId") Long empresaId, @Param("usuario") String usuario, @Param("evento") AccesoUsuario.Evento evento,
                               @Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta, Pageable pagina);
}
