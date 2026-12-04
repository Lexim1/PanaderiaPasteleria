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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import com.panaderia.security.TokenService;

@Configuration @EnableMethodSecurity
public class SecurityConfig {
    @Bean org.springframework.security.core.session.SessionRegistry sessionRegistry() {
        return new org.springframework.security.core.session.SessionRegistryImpl();
    }

    @Bean org.springframework.security.web.session.HttpSessionEventPublisher httpSessionEventPublisher() {
        return new org.springframework.security.web.session.HttpSessionEventPublisher();
    }

    @Bean PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager tokenAuthenticationManager(UsuarioDetailsService usuarios, PasswordEncoder encoder,
                                                     ApplicationEventPublisher eventos) {
        var proveedor = new DaoAuthenticationProvider(usuarios);
        proveedor.setPasswordEncoder(encoder);
        var manager = new ProviderManager(proveedor);
        manager.setAuthenticationEventPublisher(new DefaultAuthenticationEventPublisher(eventos));
        return manager;
    }

    private void jsonError(HttpServletResponse res, HttpServletRequest req, int status, String message, ObjectMapper mapper) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.setCharacterEncoding("UTF-8");
        mapper.writeValue(res.getOutputStream(), Map.of("timestamp", Instant.now(), "status", status, "error", HttpStatus.valueOf(status).getReasonPhrase(),
                "message", message, "path", req.getRequestURI()));
    }

    /** API REST sin sesión con token Bearer y HTTP Basic. */
    @Bean @Order(1)
    SecurityFilterChain apiChain(HttpSecurity http, UsuarioDetailsService uds, ObjectMapper mapper,
                                 TokenService tokens) throws Exception {
        http.securityMatcher("/api/**").userDetailsService(uds).csrf(c -> c.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/auth/token", "/api/auth/recuperar", "/api/auth/recuperar/**").permitAll()
                        .requestMatchers("/api/superadmin/**").hasRole("SUPERADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/**").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/productos/**", "/api/insumos/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/productos/**", "/api/insumos/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/productos/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/pedidos").hasAnyRole("ADMIN", "CAJERO")
                        .requestMatchers(HttpMethod.PATCH, "/api/pedidos/**").hasAnyRole("ADMIN", "CAJERO")
                        .anyRequest().authenticated())
                .httpBasic(basic -> basic.authenticationEntryPoint((req, res, ex) -> jsonError(res, req, 401, "Credenciales inválidas, cuenta bloqueada o no proporcionadas", mapper)))
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt.decoder(tokens.decoder()).jwtAuthenticationConverter(tokens::autenticar))
                        .authenticationEntryPoint((req, res, ex) -> jsonError(res, req, 401, "Token inválido, vencido o cuenta sin acceso", mapper))
                        .accessDeniedHandler((req, res, ex) -> jsonError(res, req, 403, "Acceso denegado", mapper)))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> jsonError(res, req, 401, "Credenciales inválidas, cuenta bloqueada o no proporcionadas", mapper))
                        .accessDeniedHandler((req, res, ex) -> jsonError(res, req, 403, "Acceso denegado", mapper)));
        return http.build();
    }

    /** Panel web con sesión y CSRF. /superadmin queda reservado al rol SUPERADMIN. */
    @Bean @Order(2)
    SecurityFilterChain panelChain(HttpSecurity http, UsuarioDetailsService uds, AccesoService accesos,
                                   org.springframework.security.core.session.SessionRegistry sesiones) throws Exception {
        http.sessionManagement(s -> s.maximumSessions(-1).sessionRegistry(sesiones)
                        .expiredSessionStrategy(event -> event.getResponse().sendRedirect("/login?credencialesActualizadas")))
                .userDetailsService(uds).authorizeHttpRequests(a -> a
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
