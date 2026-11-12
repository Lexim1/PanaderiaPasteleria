package com.panaderia.repository;

import com.panaderia.domain.Empresa;
import com.panaderia.domain.EstadoEmpresa;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface EmpresaRepository extends JpaRepository<Empresa, Long> {
    boolean existsByRucIgnoreCase(String ruc);

    Optional<Empresa> findByRucIgnoreCase(String ruc);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Empresa e where e.id=:id")
    Optional<Empresa> bloquear(@Param("id") Long id);

    @Query("""
        select e from Empresa e
        where (:estado is null or e.estadoEmpresa=:estado)
          and (:q is null or lower(e.ruc) like :q or lower(e.razonSocial) like :q or lower(coalesce(e.nombreComercial,'')) like :q)
        order by e.id desc""")
    List<Empresa> buscar(@Param("estado") EstadoEmpresa estado, @Param("q") String q);
}
