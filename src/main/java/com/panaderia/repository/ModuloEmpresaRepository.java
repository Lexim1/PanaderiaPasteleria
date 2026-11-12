package com.panaderia.repository;

import com.panaderia.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface ModuloEmpresaRepository extends JpaRepository<ModuloEmpresa, Long> {
    List<ModuloEmpresa> findByEmpresaId(Long empresaId);

    Optional<ModuloEmpresa> findByEmpresaIdAndModulo(Long empresaId, Modulo modulo);

    /** Un módulo sin fila se considera habilitado; solo una fila con activo=false lo oculta. */
    boolean existsByEmpresaIdAndModuloAndActivoFalse(Long empresaId, Modulo modulo);
}
