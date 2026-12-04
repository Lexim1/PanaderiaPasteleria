package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.ClaveEntrada;
import com.panaderia.dto.PlataformaDto.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

/**
 * Administración global de la plataforma (RF-PL-01..08, RF-AL-01..02). Solo la usa el rol SUPERADMIN:
 * cada operación lo comprueba de nuevo, además del filtro de rutas, porque el aislamiento no debe depender de un único control.
 */
@Service @RequiredArgsConstructor @Transactional
public class PlataformaService {
    private final EmpresaContexto ctx;
    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;
    private final SolicitudBajaRepository bajas;
    private final ModulosService modulos;
    private final AuditoriaGlobalService auditoria;
    private final AccesoService accesos;
    private final ServicioCorreo correo;
    private final PasswordEncoder encoder;
    @Value("${app.empresa.estado-inicial:ACTIVA}") private EstadoEmpresa estadoInicialPorDefecto;
    @Value("${app.seguridad.restablecer-al-reactivar:true}") private boolean restablecerAlReactivar;

    private Usuario superadmin() {
        var u = ctx.usuario();
        if (!u.isSuperadmin() || !u.isActivo()) throw new AccessDeniedException("Solo el superadministrador de la plataforma puede realizar esta operación");
        return u;
    }

    // ---------- Empresas ----------

    /** RF-PL-01 (+ RF-AL-01 cuando se incluye al administrador inicial). */
    public Map<String, Object> crearEmpresa(EmpresaEntrada d) {
        var su = superadmin();
        String ruc = d.ruc().trim().toUpperCase(Locale.ROOT);
        if (empresas.existsByRucIgnoreCase(ruc)) throw new NegocioException("El RUC o identificador tributario " + ruc + " ya está registrado para otra empresa");
        var inicial = d.estadoInicial() != null ? d.estadoInicial() : estadoInicialPorDefecto;
        if (inicial != EstadoEmpresa.ACTIVA && inicial != EstadoEmpresa.PENDIENTE)
            throw new IllegalArgumentException("El estado inicial de una empresa solo puede ser PENDIENTE o ACTIVA");
        var e = new Empresa();
        e.setRuc(ruc);
        e.setRazonSocial(d.razonSocial().trim());
        e.setNombreComercial(d.nombreComercial() == null || d.nombreComercial().isBlank() ? d.razonSocial().trim() : d.nombreComercial().trim());
        e.setCreadaEn(LocalDateTime.now());
        e.aplicarEstado(inicial, "Alta realizada por " + su.getUsername());
        empresas.saveAndFlush(e);
        modulos.sembrar(e);
        auditoria.registrar(su.getUsername(), "EMPRESA", "CREAR_EMPRESA", e, "RUC " + ruc + ", estado inicial " + inicial);
        var r = new LinkedHashMap<String, Object>(resumen(e));
        if (d.administrador() != null) {
            if (inicial != EstadoEmpresa.ACTIVA)
                throw new NegocioException("El administrador inicial solo se crea en una empresa ACTIVA; active la empresa y luego cree la cuenta");
            r.put("administrador", crearAdminInterno(su, e, d.administrador()));
        }
        return r;
    }

    public Map<String, Object> editarEmpresa(Long id, EmpresaEdicion d) {
        var su = superadmin();
        var e = empresa(id);
        e.setRazonSocial(d.razonSocial().trim());
        e.setNombreComercial(d.nombreComercial() == null || d.nombreComercial().isBlank() ? d.razonSocial().trim() : d.nombreComercial().trim());
        auditoria.registrar(su.getUsername(), "EMPRESA", "EDITAR_EMPRESA", e, "Razón social / nombre comercial actualizados");
        return resumen(e);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listar(EstadoEmpresa estado, String q) {
        superadmin();
        String filtro = q == null || q.isBlank() ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        return empresas.buscar(estado, filtro).stream().map(this::resumen).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> detalle(Long id) {
        superadmin();
        var e = empresa(id);
        var r = new LinkedHashMap<String, Object>(resumen(e));
        r.put("usuarios", usuarios.findByEmpresaId(id).stream().map(this::vistaUsuario).toList());
        r.put("modulos", modulos.listar(id));
        r.put("solicitudesBaja", bajas.findByEmpresaIdOrderByIdDesc(id).stream().map(this::vistaBaja).toList());
        return r;
    }

    /** RF-PL-02. ARCHIVADA y SOLICITUD_DE_BAJA tienen sus propios flujos (RF-PL-05/07/08). */
    public Map<String, Object> cambiarEstado(Long id, CambioEstado d) {
        var su = superadmin();
        var e = empresas.bloquear(id).orElseThrow(() -> new NoSuchElementException("Empresa no encontrada"));
        var actual = e.getEstadoEmpresa();
        var nuevo = d.estado();
        if (actual == nuevo) throw new NegocioException("La empresa ya está en estado " + nuevo);
        if (nuevo == EstadoEmpresa.ARCHIVADA || nuevo == EstadoEmpresa.SOLICITUD_DE_BAJA)
            throw new NegocioException("El estado " + nuevo + " se alcanza mediante el flujo de baja (solicitud y procesamiento)");
        if (actual == EstadoEmpresa.ARCHIVADA) throw new NegocioException("Una empresa ARCHIVADA se restablece con la operación de reactivación");
        if (nuevo == EstadoEmpresa.PENDIENTE) throw new NegocioException("Una empresa existente no vuelve a PENDIENTE");
        if ((nuevo == EstadoEmpresa.SUSPENDIDA || nuevo == EstadoEmpresa.DESACTIVADA) && (d.motivo() == null || d.motivo().isBlank()))
            throw new IllegalArgumentException("Indique el motivo para " + (nuevo == EstadoEmpresa.SUSPENDIDA ? "suspender" : "desactivar") + " la empresa");
        if (actual == EstadoEmpresa.SOLICITUD_DE_BAJA && nuevo == EstadoEmpresa.ACTIVA) {
            bajas.findFirstByEmpresaIdAndEstadoOrderByIdDesc(id, SolicitudBaja.Estado.PENDIENTE).ifPresent(sb -> {
                sb.setEstado(SolicitudBaja.Estado.PROCESADA);
                sb.setEstadoFinal(EstadoEmpresa.ACTIVA);
                sb.setProcesadaPor(su.getUsername());
                sb.setProcesadaEn(LocalDateTime.now());
                sb.setComentarioProceso("Solicitud rechazada: " + d.motivo());
            });
        }
        e.aplicarEstado(nuevo, d.motivo());
        auditoria.registrar(su.getUsername(), "EMPRESA", "ESTADO_" + nuevo, e, actual + " -> " + nuevo + ". Motivo: " + Objects.toString(d.motivo(), "(no indicado)"));
        return resumen(e);
    }

    // ---------- Módulos (RF-PL-03) ----------

    @Transactional(readOnly = true)
    public List<Map<String, Object>> modulos(Long id) {
        superadmin();
        empresa(id);
        return modulos.listar(id);
    }

    public List<Map<String, Object>> actualizarModulos(Long id, ModulosEntrada d) {
        var su = superadmin();
        var e = empresas.bloquear(id).orElseThrow(() -> new NoSuchElementException("Empresa no encontrada"));
        var cambios = modulos.actualizar(e, d.modulos());
        auditoria.registrar(su.getUsername(), "MODULOS", "ACTUALIZAR_MODULOS", e, cambios.isEmpty() ? "Sin cambios" : String.join("; ", cambios));
        return modulos.listar(id);
    }

    // ---------- Administrador inicial (RF-AL-01, RF-AL-02) ----------

    public Map<String, Object> crearAdministrador(Long empresaId, AdminEntrada d) {
        var su = superadmin();
        var e = empresas.bloquear(empresaId).orElseThrow(() -> new NoSuchElementException("Empresa no encontrada"));
        return crearAdminInterno(su, e, d);
    }

    private Map<String, Object> crearAdminInterno(Usuario su, Empresa e, AdminEntrada d) {
        if (e.getEstadoEmpresa() != EstadoEmpresa.ACTIVA)
            throw new NegocioException("La cuenta inicial del administrador solo se crea en una empresa ACTIVA (estado actual: " + e.getEstadoEmpresa() + ")");
        if (usuarios.findFirstByEmpresaIdAndPrincipalTrue(e.getId()).isPresent())
            throw new NegocioException("La empresa ya tiene administrador principal; use el restablecimiento de contraseña si perdió el acceso");
        String username = d.username().trim();
        if (usuarios.findByUsername(username).isPresent()) throw new NegocioException("El usuario " + username + " ya está registrado");
        String temporal = CuentaService.temporal();
        var u = new Usuario();
        u.setEmpresa(e);
        u.setUsername(username);
        u.setNombres(d.nombres().trim());
        u.setApellidos(d.apellidos().trim());
        u.setRol(Usuario.Rol.ADMIN);
        u.setPassword(encoder.encode(temporal));
        u.setCambioClavePendiente(true);
        u.setPrincipal(true);
        u.setRequiereCorreo(true);
        u.setActivo(true);
        if (d.correo() != null && !d.correo().isBlank()) {
            u.setCorreoRecuperacion(d.correo().trim().toLowerCase(Locale.ROOT));
            u.setCorreoVerificado(false);
        }
        usuarios.saveAndFlush(u);
        auditoria.registrar(su.getUsername(), "CUENTA", "CREAR_ADMIN_INICIAL", e, "Administrador principal " + username + " creado con contraseña temporal (solo se guarda su hash)");
        boolean correoEnviado = false;
        if (u.getCorreoRecuperacion() != null) {
            var resultadoCorreo=correo.enviar(u.getCorreoRecuperacion(), "Acceso inicial a la plataforma",
                    "Se creó su cuenta de administrador para " + e.getRazonSocial() + ". Usuario: " + username
                            + ". El proveedor le entregará la contraseña temporal por un canal seguro. En su primer ingreso deberá cambiarla y verificar un correo de recuperación.");
            correoEnviado = resultadoCorreo==ServicioCorreo.Resultado.ACEPTADO_SMTP;
        }
        var r = new LinkedHashMap<String, Object>(vistaUsuario(u));
        r.put("claveTemporal", temporal);
        r.put("aviso", "Esta contraseña temporal se muestra una sola vez y no se almacena en texto plano. Debe cambiarse en el primer acceso.");
        r.put("instruccionesEnviadasPorCorreo", correoEnviado);
        return r;
    }

    /** El administrador perdió el acceso y no tiene correo verificado: el proveedor emite una nueva contraseña temporal. */
    public Map<String, Object> restablecerClaveUsuario(Long empresaId, Long usuarioId) {
        var su = superadmin();
        var e = empresa(empresaId);
        var u = usuarios.findById(usuarioId).filter(x -> x.getEmpresa() != null && x.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new NoSuchElementException("Usuario no encontrado en la empresa"));
        if (u.getRol() != Usuario.Rol.ADMIN) throw new NegocioException("El proveedor solo restablece contraseñas de administradores; el personal lo gestiona su administrador");
        String temporal = CuentaService.temporal();
        u.setPassword(encoder.encode(temporal));
        u.setCambioClavePendiente(true);
        u.setIntentosFallidos(0);
        u.setBloqueadoHasta(null);
        auditoria.registrar(su.getUsername(), "CUENTA", "RESTABLECER_CLAVE_ADMIN", e, "Contraseña temporal emitida para " + u.getUsername());
        return Map.of("id", u.getId(), "username", u.getUsername(), "claveTemporal", temporal,
                "aviso", "Se muestra una sola vez; el usuario debe cambiarla en su próximo ingreso");
    }

    public Map<String, Object> desbloquearUsuario(Long usuarioId) {
        var su = superadmin();
        var u = usuarios.findById(usuarioId).orElseThrow(() -> new NoSuchElementException("Usuario no encontrado"));
        accesos.desbloquear(u, su.getUsername());
        auditoria.registrar(su.getUsername(), "CUENTA", "DESBLOQUEAR_USUARIO", u.getEmpresa(), "Usuario " + u.getUsername() + " desbloqueado");
        return Map.of("id", u.getId(), "username", u.getUsername(), "bloqueado", false);
    }

    // ---------- Baja y reactivación (RF-PL-07, RF-PL-08) ----------

    @Transactional(readOnly = true)
    public List<Map<String, Object>> solicitudesBaja(SolicitudBaja.Estado estado) {
        superadmin();
        return bajas.findByEstadoOrderByIdDesc(estado == null ? SolicitudBaja.Estado.PENDIENTE : estado).stream().map(sb -> {
            var m = new LinkedHashMap<String, Object>(vistaBaja(sb));
            m.put("empresaId", sb.getEmpresa().getId());
            m.put("empresa", sb.getEmpresa().getRazonSocial());
            return (Map<String, Object>) m;
        }).toList();
    }

    public Map<String, Object> procesarBaja(Long empresaId, ProcesarBaja d) {
        var su = superadmin();
        if (d.estadoFinal() != EstadoEmpresa.SUSPENDIDA && d.estadoFinal() != EstadoEmpresa.ARCHIVADA)
            throw new IllegalArgumentException("El estado final de una baja es SUSPENDIDA o ARCHIVADA");
        var e = empresas.bloquear(empresaId).orElseThrow(() -> new NoSuchElementException("Empresa no encontrada"));
        if (e.getEstadoEmpresa() != EstadoEmpresa.SOLICITUD_DE_BAJA) throw new NegocioException("La empresa no tiene una solicitud de baja en curso (estado: " + e.getEstadoEmpresa() + ")");
        var sb = bajas.findFirstByEmpresaIdAndEstadoOrderByIdDesc(empresaId, SolicitudBaja.Estado.PENDIENTE)
                .orElseThrow(() -> new NegocioException("No existe una solicitud de baja pendiente"));
        sb.setEstado(SolicitudBaja.Estado.PROCESADA);
        sb.setEstadoFinal(d.estadoFinal());
        sb.setProcesadaPor(su.getUsername());
        sb.setProcesadaEn(LocalDateTime.now());
        sb.setComentarioProceso(d.motivo());
        e.aplicarEstado(d.estadoFinal(), d.motivo());
        auditoria.registrar(su.getUsername(), "EMPRESA", "PROCESAR_BAJA", e,
                "Solicitud #" + sb.getId() + " procesada. Estado final " + d.estadoFinal() + ". Motivo: " + d.motivo()
                        + ". Sesiones invalidadas, catálogo público/notificaciones/integraciones deshabilitados; datos conservados por archivado lógico");
        var r = new LinkedHashMap<String, Object>(resumen(e));
        r.put("solicitud", vistaBaja(sb));
        return r;
    }

    /**
     * RF-PL-08. Con la política de restablecimiento activa (app.seguridad.restablecer-al-reactivar) el administrador principal recibe una
     * contraseña temporal nueva y el resto del personal queda inactivo hasta que el administrador lo vuelva a autorizar.
     */
    public Map<String, Object> reactivar(Long empresaId, Reactivacion d) {
        var su = superadmin();
        var e = empresas.bloquear(empresaId).orElseThrow(() -> new NoSuchElementException("Empresa no encontrada"));
        if (e.getEstadoEmpresa() != EstadoEmpresa.ARCHIVADA) throw new NegocioException("Solo se reactiva una empresa ARCHIVADA (estado: " + e.getEstadoEmpresa() + ")");
        boolean restablecer = d.restablecerCredenciales() != null ? d.restablecerCredenciales() : restablecerAlReactivar;
        e.aplicarEstado(EstadoEmpresa.ACTIVA, "Reactivada: " + d.motivo());
        var r = new LinkedHashMap<String, Object>(resumen(e));
        var detalle = new StringBuilder("Reactivación. Motivo: " + d.motivo());
        if (restablecer) {
            int inactivados = 0;
            for (var u : usuarios.findByEmpresaId(empresaId)) {
                if (u.isPrincipal()) {
                    String temporal = CuentaService.temporal();
                    u.setActivo(true);
                    u.setPassword(encoder.encode(temporal));
                    u.setCambioClavePendiente(true);
                    u.setIntentosFallidos(0);
                    u.setBloqueadoHasta(null);
                    r.put("administrador", Map.of("username", u.getUsername(), "claveTemporal", temporal,
                            "aviso", "Se muestra una sola vez; el administrador debe cambiarla en su primer ingreso"));
                } else if (u.isActivo()) {
                    u.setActivo(false);
                    inactivados++;
                }
            }
            r.put("personalDesactivadoPendienteDeAutorizar", inactivados);
            detalle.append(". Credenciales restablecidas; ").append(inactivados).append(" usuario(s) del personal quedan inactivos hasta su reautorización");
        }
        auditoria.registrar(su.getUsername(), "EMPRESA", "REACTIVAR_EMPRESA", e, detalle.toString());
        return r;
    }

    // ---------- Auditoría (RF-PL-04) y cuenta propia ----------

    @Transactional(readOnly = true)
    public List<AuditoriaGlobal> consultarAuditoria(Long empresaId, String categoria, String accion, LocalDate desde, LocalDate hasta, int limite) {
        superadmin();
        return auditoria.consultar(empresaId, categoria, accion, desde, hasta, limite);
    }

    public void cambiarClave(ClaveEntrada d) {
        var u = superadmin();
        if (!encoder.matches(d.actual(), u.getPassword())) throw new NegocioException("La contraseña actual no coincide");
        if (d.actual().equals(d.nueva())) throw new IllegalArgumentException("La nueva contraseña debe ser diferente");
        u.setPassword(encoder.encode(d.nueva()));
        u.setCambioClavePendiente(false);
        u.setClaveActualizadaEn(LocalDateTime.now());
        auditoria.registrar(u.getUsername(), "SEGURIDAD", "CAMBIAR_CLAVE", null, "Contraseña del superadministrador actualizada");
    }

    // ---------- Vistas ----------

    private Empresa empresa(Long id) {
        return empresas.findById(id).orElseThrow(() -> new NoSuchElementException("Empresa no encontrada"));
    }

    private Map<String, Object> resumen(Empresa e) {
        var m = new LinkedHashMap<String, Object>();
        m.put("id", e.getId());
        m.put("ruc", e.getRuc());
        m.put("razonSocial", e.getRazonSocial());
        m.put("nombreComercial", e.getNombreComercial());
        m.put("estadoEmpresa", e.getEstadoEmpresa());
        m.put("operativa", e.isEstado());
        m.put("motivoEstado", e.getMotivoEstado());
        m.put("creadaEn", e.getCreadaEn());
        m.put("estadoActualizadoEn", e.getEstadoActualizadoEn());
        var lista = usuarios.findByEmpresaId(e.getId());
        m.put("totalUsuarios", lista.size());
        m.put("administradorPrincipal", lista.stream().filter(Usuario::isPrincipal).map(Usuario::getUsername).findFirst().orElse(null));
        return m;
    }

    private Map<String, Object> vistaUsuario(Usuario u) {
        var m = new LinkedHashMap<String, Object>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("nombres", u.getNombres());
        m.put("apellidos", u.getApellidos());
        m.put("rol", u.getRol());
        m.put("activo", u.isActivo());
        m.put("principal", u.isPrincipal());
        m.put("cambioClavePendiente", u.isCambioClavePendiente());
        m.put("correoRecuperacion", u.getCorreoRecuperacion());
        m.put("correoVerificado", u.isCorreoVerificado());
        m.put("bloqueado", u.estaBloqueado());
        m.put("ultimoAcceso", u.getUltimoAcceso());
        return m;
    }

    private Map<String, Object> vistaBaja(SolicitudBaja sb) {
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
}
