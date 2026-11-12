package com.panaderia.repository;

import com.panaderia.domain.Modulo;
import com.panaderia.domain.PermisoUsuario;
import com.panaderia.domain.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PermisoUsuarioRepository extends JpaRepository<PermisoUsuario,Long> {
    List<PermisoUsuario> findByEmpresaIdAndUsuarioIdAndRol(Long empresa, Long usuario, Usuario.Rol rol);
    Optional<PermisoUsuario> findByEmpresaIdAndUsuarioIdAndModulo(Long empresa, Long usuario, Modulo modulo);
}
