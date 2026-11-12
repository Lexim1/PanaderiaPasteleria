package com.panaderia.repository;

import com.panaderia.domain.LoteInventario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface LoteInventarioRepository extends JpaRepository<LoteInventario,Long> {
    List<LoteInventario> findByEmpresaIdOrderByVencimientoAscIdAsc(Long empresa);
    List<LoteInventario> findByEmpresaIdAndExistenciaIdOrderByVencimientoAscIdAsc(Long empresa, Long existencia);
    Optional<LoteInventario> findByEmpresaIdAndExistenciaIdAndCodigoIgnoreCase(Long empresa, Long existencia, String codigo);
}
