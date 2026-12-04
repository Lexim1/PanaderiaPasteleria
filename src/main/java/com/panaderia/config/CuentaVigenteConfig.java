package com.panaderia.config;

import com.panaderia.domain.Modulo;
import com.panaderia.repository.UsuarioRepository;
import com.panaderia.service.ModulosService;
import com.panaderia.service.PermisosService;
import jakarta.servlet.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;

/**
 * Revalida en cada solicitud, contra la base de datos, que la cuenta siga vigente (RNF-08: sin caché para permisos):
 * usuario activo, empresa operativa, contraseña temporal cambiada, correo de recuperación verificado y módulo habilitado.
 * También separa el mundo de la plataforma (SUPERADMIN) del de las empresas.
 */
@Configuration @RequiredArgsConstructor
public class CuentaVigenteConfig implements WebMvcConfigurer {
    private final UsuarioRepository usuarios;
    private final ModulosService modulos;
    private final PermisosService permisos;

    private static boolean estatico(String uri) {
        return uri.startsWith("/css/") || uri.startsWith("/js/") || uri.startsWith("/swagger-ui") || uri.startsWith("/v3/api-docs") || uri.equals("/favicon.ico");
    }

    private static boolean esClave(String uri) {
        return uri.equals("/cambiar-clave") || uri.endsWith("/gestion/clave") || uri.equals("/gestion/api/clave") || uri.equals("/api/superadmin/clave") || uri.equals("/superadmin/api/clave");
    }

    private static boolean esCorreo(String uri) {
        return uri.contains("/correo-recuperacion") || uri.endsWith("/gestion/cuenta") || uri.equals("/gestion/api/cuenta");
    }

    private static boolean esApi(String uri) {
        return uri.startsWith("/api/") || uri.startsWith("/gestion/api/") || uri.startsWith("/superadmin/api/");
    }

    private static boolean deplataforma(String uri) {
        return uri.equals("/superadmin") || uri.startsWith("/superadmin/") || uri.startsWith("/api/superadmin/");
    }

    private static void negar(HttpServletRequest req, HttpServletResponse res, String mensaje) throws java.io.IOException {
        if (esApi(req.getRequestURI())) {
            res.setStatus(403);
            res.setContentType("application/json");
            res.setCharacterEncoding("UTF-8");
            res.getWriter().write("{\"status\":403,\"error\":\"Forbidden\",\"message\":\"" + mensaje.replace("\"", "'") + "\",\"path\":\"" + req.getRequestURI() + "\"}");
        } else res.sendError(403, mensaje);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
                var auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) return true;
                String uri = req.getRequestURI();
                var u = usuarios.findByUsername(auth.getName()).orElse(null);
                if (u == null || !u.isActivo() || (u.getEmpresa() != null && !u.getEmpresa().isEstado())) {
                    var sesion = req.getSession(false);
                    if (sesion != null) sesion.invalidate();
                    negar(req, res, "Cuenta inactiva o empresa sin acceso al servicio");
                    return false;
                }
                if (estatico(uri) || uri.equals("/api/auth/me")) return true;

                if (u.isSuperadmin()) {
                    if (!deplataforma(uri) && !uri.startsWith("/api/auth/")) {
                        if (esApi(uri)) { negar(req, res, "La cuenta de plataforma solo administra empresas desde /superadmin"); return false; }
                        res.sendRedirect("/superadmin");
                        return false;
                    }
                    if (u.isCambioClavePendiente() && !esClave(uri) && !uri.equals("/superadmin")) {
                        negar(req, res, "Cambie su contraseña temporal en POST /api/superadmin/clave");
                        return false;
                    }
                    return true;
                }
                if (deplataforma(uri)) { negar(req, res, "Operación reservada al superadministrador de la plataforma"); return false; }

                if (u.isCambioClavePendiente() && !esClave(uri) && !uri.equals("/gestion/api/cuenta") && !uri.equals("/api/gestion/cuenta")) {
                    if (esApi(uri)) negar(req, res, u.claveAdministrada() ? "Solicite al administrador de su empresa que defina su contraseña" : "Cambie su contraseña temporal en /api/gestion/clave");
                    else res.sendRedirect("/cambiar-clave");
                    return false;
                }
                if (!u.claveAdministrada() && u.isRequiereCorreo() && !u.isCorreoVerificado() && !esClave(uri) && !esCorreo(uri)) {
                    if (esApi(uri)) negar(req, res, "Registre y verifique su correo de recuperación (POST /api/gestion/correo-recuperacion) antes de operar");
                    else res.sendRedirect("/cambiar-clave");
                    return false;
                }
                Modulo modulo = ModulosService.deRuta(uri);
                if (modulo != null && !modulos.habilitado(u.getEmpresa().getId(), modulo)) {
                    negar(req, res, "El módulo " + modulo + " está deshabilitado para su empresa");
                    return false;
                }
                if (modulo != null && !permisos.permite(u, modulo, !java.util.Set.of("GET","HEAD","OPTIONS").contains(req.getMethod()))) {
                    negar(req, res, "No tiene permiso para esta operación de " + modulo);
                    return false;
                }
                return true;
            }
        }).excludePathPatterns("/login", "/error", "/error/**", "/logout", "/recuperar", "/api/auth/token", "/api/auth/recuperar", "/api/auth/recuperar/**");
    }
}
