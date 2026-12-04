package com.panaderia.repository;
import com.panaderia.domain.RestauracionSistema;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface RestauracionSistemaRepository extends JpaRepository<RestauracionSistema,Long> {
    List<RestauracionSistema> findTop100ByOrderByIdDesc();
}
