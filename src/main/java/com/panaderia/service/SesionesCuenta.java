package com.panaderia.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Cierra las sesiones previas solo después de confirmar el cambio de contraseña. */
@Service @RequiredArgsConstructor
public class SesionesCuenta {
    private final SessionRegistry sesiones;
    public void invalidarTrasConfirmar(String usuario) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { invalidar(usuario); }
            });
        } else invalidar(usuario);
    }
    private void invalidar(String usuario) {
        for (var principal : sesiones.getAllPrincipals()) {
            String nombre = principal instanceof UserDetails d ? d.getUsername() : principal.toString();
            if (usuario.equals(nombre)) sesiones.getAllSessions(principal, false).forEach(s -> s.expireNow());
        }
    }
}
