package com.panaderia.repository;

import com.panaderia.domain.ExistenciaAlmacen;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ExistenciaRepository extends JpaRepository<ExistenciaAlmacen,Long> {
    List<ExistenciaAlmacen> findByEmpresaId(Long empresa);
    List<ExistenciaAlmacen> findByEmpresaIdAndProductoId(Long empresa, Long producto);
    List<ExistenciaAlmacen> findByEmpresaIdAndInsumoId(Long empresa, Long insumo);
}
