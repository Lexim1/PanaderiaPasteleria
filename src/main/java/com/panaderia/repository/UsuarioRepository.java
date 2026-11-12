package com.panaderia.repository;

import com.panaderia.domain.Usuario;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    List<Usuario> findByEmpresaId(Long empresaId);

    Optional<Usuario> findByUsername(String username);

    boolean existsByRol(Usuario.Rol rol);

    Optional<Usuario> findFirstByEmpresaIdAndPrincipalTrue(Long empresaId);

    List<Usuario> findByEmpresaIdAndRol(Long empresaId, Usuario.Rol rol);

    /** Correos de recuperación verificados: sirven para recuperar la contraseña (RF-AL-05). */
    List<Usuario> findByCorreoRecuperacionIgnoreCaseAndCorreoVerificadoTrue(String correo);
}
