package com.panaderia.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panaderia.security.SeguridadEventos;
import com.panaderia.security.UsuarioDetailsService;
import com.panaderia.service.AccesoService;
import jakarta.servlet.http.*;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.*;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import java.time.Instant;
import java.util.*;

@Configuration @EnableMethodSecurity
public class SecurityConfig {
    @Bean PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private void jsonError(HttpServletResponse res, HttpServletRequest req, int status, String message, ObjectMapper mapper) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.setCharacterEncoding("UTF-8");
        mapper.writeValue(res.getOutputStream(), Map.of("timestamp", Instant.now(), "status", status, "error", HttpStatus.valueOf(status).getReasonPhrase(),
                "message", message, "path", req.getRequestURI()));
    }

    /** API REST sin sesión (HTTP Basic). La recuperación de contraseña es pública; la administración global exige SUPERADMIN. */
    @Bean @Order(1)
    SecurityFilterChain apiChain(HttpSecurity http, UsuarioDetailsService uds, ObjectMapper mapper) throws Exception {
        http.securityMatcher("/api/**").userDetailsService(uds).csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/auth/recuperar", "/api/auth/recuperar/**").permitAll()
                        .requestMatchers("/api/superadmin/**").hasRole("SUPERADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/productos/**", "/api/insumos/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/productos/**", "/api/insumos/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/productos/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/pedidos").hasAnyRole("ADMIN", "CAJERO")
                        .requestMatchers(HttpMethod.PATCH, "/api/pedidos/**").hasAnyRole("ADMIN", "CAJERO")
                        .anyRequest().authenticated())
                .httpBasic(basic -> basic.authenticationEntryPoint((req, res, ex) -> jsonError(res, req, 401, "Credenciales inválidas, cuenta bloqueada o no proporcionadas", mapper)))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> jsonError(res, req, 401, "Credenciales inválidas, cuenta bloqueada o no proporcionadas", mapper))
                        .accessDeniedHandler((req, res, ex) -> jsonError(res, req, 403, "Acceso denegado", mapper)));
        return http.build();
    }

    /** Panel web con sesión y CSRF. /superadmin queda reservado al rol SUPERADMIN. */
    @Bean @Order(2)
    SecurityFilterChain panelChain(HttpSecurity http, UsuarioDetailsService uds, AccesoService accesos) throws Exception {
        http.userDetailsService(uds).authorizeHttpRequests(a -> a
                        .requestMatchers("/login", "/recuperar", "/css/**", "/js/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/superadmin", "/superadmin/**").hasRole("SUPERADMIN")
                        .anyRequest().authenticated())
                .formLogin(f -> f.loginPage("/login").permitAll().successHandler((req, res, auth) -> {
                    accesos.ingreso(auth.getName(), SeguridadEventos.ip(auth), "Panel web");
                    res.sendRedirect(req.getContextPath() + "/");
                }))
                .logout(l -> l.addLogoutHandler((req, res, auth) -> {
                    if (auth != null) accesos.cierre(auth.getName(), SeguridadEventos.ip(auth));
                }).logoutSuccessUrl("/login?logout"));
        return http.build();
    }
}
