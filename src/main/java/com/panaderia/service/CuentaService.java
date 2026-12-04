package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.domain.AccesoUsuario.Evento;
import com.panaderia.dto.PlataformaDto.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;

/**
 * Seguridad de cuenta: correo de recuperación (RF-AL-04), recuperación de contraseña (RF-AL-05),
 * solicitud de baja del servicio (RF-PL-05) y reinicio de credenciales del personal.
 * Los métodos que cuentan intentos usan noRollbackFor para que el contador sobreviva al rechazo.
 */
@Service @RequiredArgsConstructor
public class CuentaService {
    private static final int MAX_INTENTOS_CODIGO = 5;
    private static final int MAX_CODIGOS_POR_HORA = 5;
    private static final String CODIGO_INVALIDO = "Código inválido o vencido";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmpresaContexto ctx;
    private final OperacionSoporte s;
    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final TokenSeguridadRepository tokens;
    private final SolicitudBajaRepository bajas;
    private final PasswordEncoder encoder;
    private final ServicioCorreo correo;
    private final AccesoService accesos;
    private final AuditoriaGlobalService global;
    private final SesionesCuenta sesiones;
    @Value("${app.correo.exponer-codigo:false}") private boolean exponerCodigo;
    @Value("${app.seguridad.codigo-minutos:15}") private int minutosCodigo;
    @Value("${app.baja.motivo-obligatorio:false}") private boolean motivoBajaObligatorio;

    // ---------- Correo de recuperación (RF-AL-04) ----------

    @Transactional(noRollbackFor = NegocioException.class)
    public Map<String, Object> solicitarVerificacionCorreo(CorreoEntrada d) {
        var u = ctx.usuario();
        if (u.claveAdministrada()) throw new AccessDeniedException("Su contraseña la gestiona el administrador de su empresa; no necesita verificar un correo para operar");
        String destino = normalizar(d.correo());
        usuarios.findByCorreoRecuperacionIgnoreCaseAndCorreoVerificadoTrue(destino).stream()
                .filter(x -> !x.getId().equals(u.getId())).findAny()
                .ifPresent(x -> { throw new NegocioException("Ese correo ya está asociado a otra cuenta"); });
        if (tokens.countByUsuarioIdAndTipoAndCreadoAfter(u.getId(), TokenSeguridad.Tipo.VERIFICAR_CORREO, LocalDateTime.now().minusHours(1)) >= MAX_CODIGOS_POR_HORA)
            throw new NegocioException("Demasiadas solicitudes de código; intente nuevamente en una hora");
        String codigo = emitir(u, TokenSeguridad.Tipo.VERIFICAR_CORREO, destino);
        var envio=correo.enviar(destino, "Código de verificación de correo",
                encabezado(u)+"Su código para verificar el correo de recuperación es " + codigo + ". Vence en " + minutosCodigo + " minutos. Si no lo solicitó, ignore este mensaje.");
        if(envio==ServicioCorreo.Resultado.FALLIDO){tokens.invalidar(u.getId(),TokenSeguridad.Tipo.VERIFICAR_CORREO);throw new NegocioException("No se pudo enviar el código. Revise la configuración de correo o intente más tarde.");}
        var r = new LinkedHashMap<String, Object>();
        r.put("mensaje", "Se envió un código de verificación a " + destino + ". Vence en " + minutosCodigo + " minutos.");
        if (correo.permiteCodigoDemo(exponerCodigo)) r.put("codigoDemo", codigo);
        return r;
    }

    @Transactional(noRollbackFor = NegocioException.class)
    public Map<String, Object> verificarCorreo(CodigoEntrada d) {
        var u = ctx.usuario();
        if (u.claveAdministrada()) throw new AccessDeniedException("Su contraseña la gestiona el administrador de su empresa");
        var t = tokens.findFirstByUsuarioIdAndTipoAndUsadoFalseOrderByIdDesc(u.getId(), TokenSeguridad.Tipo.VERIFICAR_CORREO)
                .orElseThrow(() -> new NegocioException("No hay una verificación pendiente; solicite un nuevo código"));
        comprobar(t, d.codigo());
        t.setUsado(true);
        u.setCorreoRecuperacion(t.getCorreo());
        u.setCorreoVerificado(true);
        accesos.registrar(u, Evento.CORREO_VERIFICADO, null, "Correo de recuperación verificado");
        if (u.getEmpresa() != null) s.auditar("USUARIOS", "VERIFICAR_CORREO", u.getId(), "Correo de recuperación verificado");
        else global.registrar(u.getUsername(), "SEGURIDAD", "VERIFICAR_CORREO", null, "Correo de recuperación verificado");
        return Map.of("mensaje", "Correo de recuperación verificado", "correo", t.getCorreo());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> estadoCuenta() {
        var u = ctx.usuario();
        var r = new LinkedHashMap<String, Object>();
        r.put("username", u.getUsername());
        r.put("rol", u.getRol());
        r.put("principal", u.isPrincipal());
        r.put("cambioClavePendiente", u.isCambioClavePendiente());
        r.put("correoRecuperacion", u.getCorreoRecuperacion());
        r.put("correoVerificado", u.isCorreoVerificado());
        r.put("requiereCorreo", !u.claveAdministrada() && u.isRequiereCorreo());
        r.put("claveAdministrada", u.claveAdministrada());
        r.put("ultimoAcceso", u.getUltimoAcceso());
        return r;
    }

    // ---------- Recuperación de contraseña (RF-AL-05), endpoints públicos ----------

    /** Responde siempre lo mismo exista o no el correo: no revela qué correos están registrados. */
    @Transactional
    public Map<String, Object> iniciarRecuperacion(RecuperarEntrada d) {
        String destino = normalizar(d.correo());
        var r = new LinkedHashMap<String, Object>();
        r.put("mensaje", "Si el correo está registrado y verificado, recibirá un código de recuperación. El código vence en " + minutosCodigo + " minutos.");
        var coincidencias = usuarios.findByCorreoRecuperacionIgnoreCaseAndCorreoVerificadoTrue(destino);
        if (coincidencias.size() != 1) return r;
        var u = coincidencias.get(0);
        boolean cuentaVigente = u.isActivo() && (u.getEmpresa() == null || u.getEmpresa().isEstado());
        if (!cuentaVigente || u.claveAdministrada()) return r;
        if (tokens.countByUsuarioIdAndTipoAndCreadoAfter(u.getId(), TokenSeguridad.Tipo.RECUPERAR_CLAVE, LocalDateTime.now().minusHours(1)) >= MAX_CODIGOS_POR_HORA) return r;
        String codigo = emitir(u, TokenSeguridad.Tipo.RECUPERAR_CLAVE, destino);
        var envio=correo.enviar(destino, "Recuperación de contraseña",
                encabezado(u)+"Su código de recuperación es " + codigo + ". Vence en " + minutosCodigo + " minutos y solo puede usarse una vez. Si no lo solicitó, ignore este mensaje.");
        if(envio==ServicioCorreo.Resultado.FALLIDO){tokens.invalidar(u.getId(),TokenSeguridad.Tipo.RECUPERAR_CLAVE);return r;}
        accesos.registrar(u, Evento.RECUPERACION_SOLICITADA, null, "Código de recuperación preparado para el correo verificado");
        if (correo.permiteCodigoDemo(exponerCodigo)) r.put("codigoDemo", codigo);
        return r;
    }

    @Transactional(noRollbackFor = NegocioException.class)
    public Map<String, Object> confirmarRecuperacion(RecuperarConfirmar d) {
        var coincidencias = usuarios.findByCorreoRecuperacionIgnoreCaseAndCorreoVerificadoTrue(normalizar(d.correo()));
        if (coincidencias.size() != 1) throw new NegocioException(CODIGO_INVALIDO);
        var u = coincidencias.get(0);
        if (u.claveAdministrada()) throw new NegocioException(CODIGO_INVALIDO);
        var t = tokens.findFirstByUsuarioIdAndTipoAndUsadoFalseOrderByIdDesc(u.getId(), TokenSeguridad.Tipo.RECUPERAR_CLAVE)
                .orElseThrow(() -> new NegocioException(CODIGO_INVALIDO));
        comprobar(t, d.codigo());
        if (!u.isActivo() || (u.getEmpresa() != null && !u.getEmpresa().isEstado())) throw new NegocioException(CODIGO_INVALIDO);
        t.setUsado(true);
        tokens.invalidar(u.getId(), TokenSeguridad.Tipo.RECUPERAR_CLAVE);
        u.setPassword(encoder.encode(d.nueva()));
        u.setCambioClavePendiente(false);
        u.setClaveActualizadaEn(LocalDateTime.now());
        u.setIntentosFallidos(0);
        u.setBloqueadoHasta(null);
        accesos.registrar(u, Evento.CLAVE_RECUPERADA, null, "Contraseña restablecida con código enviado al correo verificado");
        return Map.of("mensaje", "Contraseña actualizada. Ya puede iniciar sesión con la nueva contraseña.");
    }

    // ---------- Baja del servicio (RF-PL-05) ----------

    @Transactional(readOnly = true)
    public Map<String, Object> estadoBaja() {
        var u = exigirPrincipal(ctx.usuario(), false);
        var e = u.getEmpresa();
        var r = new LinkedHashMap<String, Object>();
        r.put("estadoEmpresa", e.getEstadoEmpresa());
        r.put("puedeSolicitar", e.getEstadoEmpresa() == EstadoEmpresa.ACTIVA);
        r.put("consecuencias", consecuencias());
        bajas.findFirstByEmpresaIdAndEstadoOrderByIdDesc(e.getId(), SolicitudBaja.Estado.PENDIENTE).ifPresent(sb -> r.put("solicitudPendiente", vista(sb)));
        r.put("historial", bajas.findByEmpresaIdOrderByIdDesc(e.getId()).stream().map(this::vista).toList());
        return r;
    }

    @Transactional
    public Map<String, Object> solicitarBaja(BajaEntrada d) {
        var u = exigirPrincipal(ctx.usuario(), true);
        if (!d.confirmar()) throw new IllegalArgumentException("Debe confirmar explícitamente la solicitud enviando confirmar=true");
        if (motivoBajaObligatorio && (d.motivo() == null || d.motivo().isBlank())) throw new IllegalArgumentException("Indique el motivo de la baja");
        if (!encoder.matches(d.password(), u.getPassword())) throw new NegocioException("La contraseña actual no coincide");
        var e = empresas.bloquear(u.getEmpresa().getId()).orElseThrow();
        if (e.getEstadoEmpresa() != EstadoEmpresa.ACTIVA)
            throw new NegocioException("Solo una empresa ACTIVA puede solicitar la baja (estado actual: " + e.getEstadoEmpresa() + ")");
        var sb = new SolicitudBaja();
        sb.setEmpresa(e);
        sb.setSolicitadaPor(u.getUsername());
        sb.setMotivo(d.motivo());
        bajas.save(sb);
        e.aplicarEstado(EstadoEmpresa.SOLICITUD_DE_BAJA, d.motivo());
        s.auditar("EMPRESA", "SOLICITAR_BAJA", e.getId(), "Solicitud de baja registrada por " + u.getUsername());
        global.registrar(u.getUsername(), "EMPRESA", "SOLICITUD_BAJA", e, "Solicitud de baja del servicio. Motivo: " + Objects.toString(d.motivo(), "(no indicado)"));
        var r = new LinkedHashMap<String, Object>(vista(sb));
        r.put("estadoEmpresa", e.getEstadoEmpresa());
        r.put("consecuencias", consecuencias());
        return r;
    }

    @Transactional
    public Map<String, Object> retirarSolicitudBaja() {
        var u = exigirPrincipal(ctx.usuario(), true);
        var e = empresas.bloquear(u.getEmpresa().getId()).orElseThrow();
        var sb = bajas.findFirstByEmpresaIdAndEstadoOrderByIdDesc(e.getId(), SolicitudBaja.Estado.PENDIENTE)
                .orElseThrow(() -> new NegocioException("No hay una solicitud de baja pendiente"));
        sb.setEstado(SolicitudBaja.Estado.RETIRADA);
        sb.setProcesadaPor(u.getUsername());
        sb.setProcesadaEn(LocalDateTime.now());
        e.aplicarEstado(EstadoEmpresa.ACTIVA, "Solicitud de baja retirada por el administrador");
        s.auditar("EMPRESA", "RETIRAR_BAJA", e.getId(), "Solicitud de baja retirada");
        global.registrar(u.getUsername(), "EMPRESA", "RETIRO_SOLICITUD_BAJA", e, "El administrador retiró la solicitud de baja");
        return vista(sb);
    }

    private List<String> consecuencias() {
        return List.of(
                "La empresa pasa a estado SOLICITUD_DE_BAJA y el proveedor revisará la solicitud.",
                "Mientras se revisa puede seguir operando y exportar sus datos (/api/gestion/exportacion).",
                "Al procesarse la baja, todas las sesiones y accesos de la empresa quedan bloqueados.",
                "Se deshabilitan catálogo público, notificaciones e integraciones activas.",
                "Los datos históricos no se eliminan: se conservan por archivado lógico y pueden reactivarse si se vuelve a contratar el servicio.",
                "Exporte sus datos antes de que la empresa sea archivada.");
    }

    private Map<String, Object> vista(SolicitudBaja sb) {
        var m = new LinkedHashMap<String, Object>();
        m.put("id", sb.getId());
        m.put("estado", sb.getEstado());
        m.put("solicitadaPor", sb.getSolicitadaPor());
        m.put("fecha", sb.getCreado());
        m.put("motivo", sb.getMotivo());
        m.put("procesadaPor", sb.getProcesadaPor());
        m.put("procesadaEn", sb.getProcesadaEn());
        m.put("estadoFinal", sb.getEstadoFinal());
        m.put("comentarioProceso", sb.getComentarioProceso());
        return m;
    }

    private Usuario exigirPrincipal(Usuario u, boolean estricto) {
        if (u.getEmpresa() == null || u.getRol() != Usuario.Rol.ADMIN || !u.isPrincipal())
            throw new AccessDeniedException("Solo el administrador principal de la empresa puede gestionar la baja del servicio");
        if (estricto && (u.isCambioClavePendiente() || !u.getEmpresa().isEstado())) throw new AccessDeniedException("Cuenta no habilitada");
        return u;
    }

    // ---------- Personal: restablecer clave y desbloquear (ADMIN) ----------

    @Transactional
    public Map<String, Object> restablecerClave(Long usuarioId) {
        return restablecerClave(usuarioId, null);
    }

    @Transactional
    public Map<String, Object> restablecerClave(Long usuarioId, ClaveAdministradaEntrada d) {
        s.iniciar();
        if (ctx.usuario().getRol() != Usuario.Rol.ADMIN) throw new AccessDeniedException("Solo el administrador puede definir las contraseñas del personal");
        var u = deMiEmpresa(usuarioId);
        if (u.getId().equals(ctx.usuario().getId())) throw new NegocioException("Use el cambio de contraseña para su propia cuenta");
        if (u.isPrincipal()) throw new NegocioException("La contraseña del administrador principal solo la restablece el proveedor");
        if (u.claveAdministrada()) {
            validarClaveAdministrada(d == null ? null : d.nueva(), d == null ? null : d.confirmacion());
            u.setPassword(encoder.encode(d.nueva()));
            u.setCambioClavePendiente(false);
            u.setRequiereCorreo(false);
            u.setClaveActualizadaEn(LocalDateTime.now());
            u.setIntentosFallidos(0);
            u.setBloqueadoHasta(null);
            tokens.invalidar(u.getId(), TokenSeguridad.Tipo.RECUPERAR_CLAVE);
            tokens.invalidar(u.getId(), TokenSeguridad.Tipo.VERIFICAR_CORREO);
            sesiones.invalidarTrasConfirmar(u.getUsername());
            s.auditar("USUARIOS", "DEFINIR_CLAVE_PERSONAL", u.getId(), "Contraseña definida por el administrador; sin registrar su contenido");
            accesos.registrar(u, Evento.CLAVE_CAMBIADA, null, "Contraseña definida por el administrador de la empresa");
            return Map.of("id", u.getId(), "username", u.getUsername(), "mensaje", "Contraseña actualizada. Entregue la nueva contraseña por un canal privado; el usuario ya puede ingresar.");
        }
        if (d != null && d.nueva() != null) throw new NegocioException("Para un administrador se genera una contraseña temporal que debe cambiar él mismo");
        String temporal = temporal();
        u.setPassword(encoder.encode(temporal));
        u.setCambioClavePendiente(true);
        u.setIntentosFallidos(0);
        u.setBloqueadoHasta(null);
        s.auditar("USUARIOS", "RESTABLECER_CLAVE", u.getId(), "Contraseña temporal generada; el usuario debe cambiarla");
        return Map.of("id", u.getId(), "username", u.getUsername(), "claveTemporal", temporal,
                "aviso", "Entregue esta contraseña por un canal seguro; no se vuelve a mostrar y debe cambiarse en el primer acceso");
    }

    @Transactional
    public Map<String, Object> desbloquear(Long usuarioId) {
        s.iniciar();
        var u = deMiEmpresa(usuarioId);
        accesos.desbloquear(u, ctx.usuario().getUsername());
        s.auditar("USUARIOS", "DESBLOQUEAR", u.getId(), "Cuenta desbloqueada");
        return Map.of("id", u.getId(), "username", u.getUsername(), "bloqueado", false);
    }

    private Usuario deMiEmpresa(Long id) {
        return usuarios.findById(id).filter(x -> x.getEmpresa() != null && x.getEmpresa().getId().equals(ctx.empresaId()))
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado"));
    }

    // ---------- Utilidades ----------

    public static void validarClaveAdministrada(String nueva, String confirmacion) {
        if (nueva == null || nueva.isBlank() || nueva.length() < 10 || nueva.length() > 72 || nueva.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new IllegalArgumentException("La contraseña debe tener de 10 a 72 caracteres y un máximo de 72 bytes UTF-8");
        if (!nueva.equals(confirmacion)) throw new IllegalArgumentException("Las contraseñas no coinciden");
    }

    public static String temporal() {
        byte[] bytes = new byte[18];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String emitir(Usuario u, TokenSeguridad.Tipo tipo, String destino) {
        tokens.invalidar(u.getId(), tipo);
        String codigo = String.format("%06d", RANDOM.nextInt(1_000_000));
        var t = new TokenSeguridad();
        t.setUsuario(u);
        t.setTipo(tipo);
        t.setCorreo(destino);
        t.setCodigoHash(hash(u.getId(), tipo, codigo));
        t.setExpira(LocalDateTime.now().plusMinutes(minutosCodigo));
        tokens.save(t);
        return codigo;
    }

    private void comprobar(TokenSeguridad t, String codigo) {
        if (t.isUsado() || t.getExpira().isBefore(LocalDateTime.now())) throw new NegocioException(CODIGO_INVALIDO);
        if (t.getIntentos() >= MAX_INTENTOS_CODIGO) {
            t.setUsado(true);
            throw new NegocioException(CODIGO_INVALIDO + ": superó los intentos permitidos; solicite un código nuevo");
        }
        String esperado = hash(t.getUsuario().getId(), t.getTipo(), codigo);
        if (!MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8), t.getCodigoHash().getBytes(StandardCharsets.UTF_8))) {
            t.setIntentos(t.getIntentos() + 1);
            throw new NegocioException(CODIGO_INVALIDO);
        }
    }

    private static String hash(Long usuarioId, TokenSeguridad.Tipo tipo, String codigo) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest((usuarioId + ":" + tipo + ":" + codigo).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String encabezado(Usuario u){return "Plataforma de panaderías\nEmpresa: "+(u.getEmpresa()==null?"Administración de la plataforma":u.getEmpresa().getRazonSocial())+"\nUsuario: "+u.getUsername()+"\n\n";}
    private static String normalizar(String correo) {
        return correo.trim().toLowerCase(Locale.ROOT);
    }
}
