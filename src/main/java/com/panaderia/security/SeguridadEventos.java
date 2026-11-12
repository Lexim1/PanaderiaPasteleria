package com.panaderia.security;

import com.panaderia.service.AccesoService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.event.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.*;

/** Traduce los eventos de Spring Security en historial de accesos y contador de intentos fallidos. */
@Component @RequiredArgsConstructor
public class SeguridadEventos {
    private final AccesoService accesos;

    @EventListener
    public void fallo(AbstractAuthenticationFailureEvent e) {
        var auth = e.getAuthentication();
        if (auth == null || auth.getName() == null) return;
        accesos.falloAutenticacion(auth.getName(), ip(auth), e.getException() instanceof LockedException);
    }

    /** El inicio por formulario lo registra el manejador de éxito; aquí solo se atienden las llamadas /api con HTTP Basic. */
    @EventListener
    public void exito(AuthenticationSuccessEvent e) {
        var request = request();
        if (request == null || !request.getRequestURI().startsWith("/api/")) return;
        accesos.ingresoApi(e.getAuthentication().getName(), ip(e.getAuthentication()));
    }

    public static String ip(Authentication auth) {
        return auth.getDetails() instanceof WebAuthenticationDetails d ? d.getRemoteAddress() : null;
    }

    private static HttpServletRequest request() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a ? a.getRequest() : null;
    }
}
