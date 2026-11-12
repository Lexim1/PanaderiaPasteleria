package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.domain.AccesoUsuario.Evento;
import com.panaderia.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.List;

/** Historial de accesos (RF-US-05) y bloqueo temporal por intentos fallidos. */
@Service @RequiredArgsConstructor
public class AccesoService {
    private final UsuarioRepository usuarios;
    private final AccesoUsuarioRepository accesos;
    private final AuditoriaGlobalService global;
    @Value("${app.seguridad.max-intentos:5}") private int maxIntentos;
    @Value("${app.seguridad.bloqueo-minutos:15}") private int bloqueoMinutos;
    @Value("${app.seguridad.minutos-entre-ingresos-api:10}") private int minutosIngresoApi;

    /** Los usuarios de empresa quedan en su historial; las acciones del SUPERADMIN van a la auditoría global. */
    @Transactional
    public void registrar(Usuario u, Evento evento, String ip, String detalle) {
        if (u.getEmpresa() == null) {
            global.registrar(u.getUsername(), "SEGURIDAD", evento.name(), null, detalle);
            return;
        }
        var a = new AccesoUsuario();
        a.setEmpresa(u.getEmpresa());
        a.setUsuario(u.getUsername());
        a.setEvento(evento);
        a.setIp(ip);
        a.setDetalle(detalle);
        accesos.save(a);
    }

    @Transactional
    public void ingreso(String username, String ip, String detalle) {
        usuarios.findByUsername(username).ifPresent(u -> {
            u.setUltimoAcceso(LocalDateTime.now());
            u.setIntentosFallidos(0);
            u.setBloqueadoHasta(null);
            registrar(u, Evento.INGRESO, ip, detalle);
        });
    }

    /** Acceso con HTTP Basic: se registra como máximo una vez cada pocos minutos para no llenar el historial. */
    @Transactional
    public void ingresoApi(String username, String ip) {
        usuarios.findByUsername(username).ifPresent(u -> {
            u.setIntentosFallidos(0);
            var limite = LocalDateTime.now().minusMinutes(minutosIngresoApi);
            if (u.getUltimoAcceso() == null || u.getUltimoAcceso().isBefore(limite)) {
                u.setUltimoAcceso(LocalDateTime.now());
                registrar(u, Evento.INGRESO, ip, "API (HTTP Basic)");
            }
        });
    }

    @Transactional
    public void cierre(String username, String ip) {
        usuarios.findByUsername(username).ifPresent(u -> registrar(u, Evento.CIERRE_SESION, ip, null));
    }

    @Transactional
    public void falloAutenticacion(String username, String ip, boolean cuentaBloqueada) {
        usuarios.findByUsername(username).ifPresent(u -> {
            if (cuentaBloqueada || u.estaBloqueado()) {
                registrar(u, Evento.INGRESO_FALLIDO, ip, "Cuenta bloqueada temporalmente");
                return;
            }
            int n = u.getIntentosFallidos() + 1;
            u.setIntentosFallidos(n);
            registrar(u, Evento.INGRESO_FALLIDO, ip, "Intento " + n + " de " + maxIntentos);
            if (n >= maxIntentos) {
                u.setBloqueadoHasta(LocalDateTime.now().plusMinutes(bloqueoMinutos));
                u.setIntentosFallidos(0);
                registrar(u, Evento.BLOQUEO, ip, "Bloqueo por " + bloqueoMinutos + " minutos tras " + maxIntentos + " intentos fallidos");
            }
        });
    }

    @Transactional
    public void desbloquear(Usuario objetivo, String porUsuario) {
        objetivo.setIntentosFallidos(0);
        objetivo.setBloqueadoHasta(null);
        registrar(objetivo, Evento.DESBLOQUEO, null, "Desbloqueado por " + porUsuario);
    }

    @Transactional(readOnly = true)
    public List<AccesoUsuario> consultar(Long empresaId, String usuario, Evento evento, LocalDate desde, LocalDate hasta, int limite) {
        if (desde != null && hasta != null && hasta.isBefore(desde)) throw new IllegalArgumentException("Rango de fechas inválido");
        var d = (desde == null ? LocalDate.of(2000, 1, 1) : desde).atStartOfDay();
        var h = (hasta == null ? LocalDate.of(2999, 12, 31) : hasta).plusDays(1).atStartOfDay();
        return accesos.buscar(empresaId, usuario == null || usuario.isBlank() ? null : usuario.trim(), evento, d, h,
                PageRequest.of(0, Math.max(1, Math.min(limite, 1000))));
    }
}
