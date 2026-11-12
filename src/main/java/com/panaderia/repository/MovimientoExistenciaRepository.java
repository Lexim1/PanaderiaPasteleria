package com.panaderia.repository;

import com.panaderia.domain.MovimientoExistencia;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MovimientoExistenciaRepository extends JpaRepository<MovimientoExistencia,Long> {
    List<MovimientoExistencia> findTop200ByEmpresaIdOrderByIdDesc(Long empresa);
    List<MovimientoExistencia> findTop200ByEmpresaIdAndExistenciaAlmacenIdOrderByIdDesc(Long empresa, Long almacen);
    List<MovimientoExistencia> findByEmpresaIdAndReferenciaOrderByIdAsc(Long empresa, String referencia);
}
