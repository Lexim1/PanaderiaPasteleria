package com.panaderia.repository;

import com.panaderia.domain.RespaldoSistema;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RespaldoSistemaRepository extends JpaRepository<RespaldoSistema, Long> {
    List<RespaldoSistema> findTop100ByOrderByIdDesc();
}
