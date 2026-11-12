package com.panaderia.service;

import com.panaderia.domain.Usuario;
import com.panaderia.repository.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class EmpresaContexto {
    private final UsuarioRepository usuarios;

    public EmpresaContexto(UsuarioRepository u) {
        usuarios = u;
    }

    public Usuario usuario() {
        String n = SecurityContextHolder.getContext().getAuthentication().getName();
        return usuarios.findByUsername(n).orElseThrow();
    }

    /** Empresa del usuario autenticado. El SUPERADMIN no pertenece a ninguna: nunca opera datos de una empresa (RNF-01). */
    public Long empresaId() {
        var e = usuario().getEmpresa();
        if (e == null) throw new AccessDeniedException("La cuenta de plataforma no opera datos de empresas");
        return e.getId();
    }

    public boolean admin() {
        return usuario().getRol() == Usuario.Rol.ADMIN;
    }
}
