package com.panaderia.repository;

import com.panaderia.domain.SolicitudBaja;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface SolicitudBajaRepository extends JpaRepository<SolicitudBaja, Long> {
    List<SolicitudBaja> findByEmpresaIdOrderByIdDesc(Long empresaId);

    Optional<SolicitudBaja> findFirstByEmpresaIdAndEstadoOrderByIdDesc(Long empresaId, SolicitudBaja.Estado estado);

    List<SolicitudBaja> findByEstadoOrderByIdDesc(SolicitudBaja.Estado estado);
}
