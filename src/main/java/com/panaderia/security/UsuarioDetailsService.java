package com.panaderia.security;

import com.panaderia.repository.UsuarioRepository;
import org.springframework.security.core.userdetails.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioDetailsService implements UserDetailsService {
    private final UsuarioRepository repo;

    public UsuarioDetailsService(UsuarioRepository repo) {
        this.repo = repo;
    }

    @Override @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        var u = repo.findByUsername(username).orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado"));
        // El SUPERADMIN no tiene empresa; el resto solo ingresa si su empresa está operativa (activa o con baja solicitada).
        boolean empresaOperativa = u.getEmpresa() == null ? u.isSuperadmin() : u.getEmpresa().isEstado();
        if (!u.isActivo() || !empresaOperativa) throw new UsernameNotFoundException("Cuenta inactiva");
        return User.withUsername(u.getUsername()).password(u.getPassword()).roles(u.getRol().name()).accountLocked(u.estaBloqueado()).build();
    }
}
