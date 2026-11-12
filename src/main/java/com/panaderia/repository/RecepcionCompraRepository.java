package com.panaderia.repository;

import com.panaderia.domain.RecepcionCompra;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface RecepcionCompraRepository extends JpaRepository<RecepcionCompra,Long> {
    Optional<RecepcionCompra> findByEmpresaIdAndCompraIdAndSolicitudId(Long empresa, Long compra, String solicitudId);
    List<RecepcionCompra> findByEmpresaIdAndCompraIdOrderByIdDesc(Long empresa, Long compra);
}
