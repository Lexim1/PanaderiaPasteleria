package com.panaderia.config;

import com.panaderia.domain.Usuario;
import com.panaderia.repository.UsuarioRepository;
import com.panaderia.service.AuditoriaGlobalService;
import com.panaderia.service.CuentaService;
import lombok.RequiredArgsConstructor;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

/**
 * Crea la cuenta de plataforma si no existe ninguna. La contraseña sale de app.superadmin.password (variable
 * APP_SUPERADMIN_PASSWORD). Si no se define, se genera una aleatoria que se muestra una sola vez en el registro y debe cambiarse.
 */
@Component @Order(0) @RequiredArgsConstructor
public class SuperadminInicial implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SuperadminInicial.class);
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final AuditoriaGlobalService auditoria;
    @Value("${app.superadmin.username:superadmin}") private String username;
    @Value("${app.superadmin.password:}") private String password;

    @Override @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.existsByRol(Usuario.Rol.SUPERADMIN)) return;
        if (usuarios.findByUsername(username).isPresent())
            throw new IllegalStateException("No se puede crear el superadministrador: el usuario '" + username + "' ya existe con otro rol. Defina app.superadmin.username");
        boolean generada = password == null || password.isBlank();
        if (!generada && password.length() < 10) throw new IllegalStateException("app.superadmin.password debe tener al menos 10 caracteres");
        String clave = generada ? CuentaService.temporal() : password;
        var u = new Usuario();
        u.setUsername(username);
        u.setNombres("Superadministrador");
        u.setApellidos("Plataforma");
        u.setRol(Usuario.Rol.SUPERADMIN);
        u.setPassword(encoder.encode(clave));
        u.setCambioClavePendiente(generada);
        u.setActivo(true);
        u.setClaveActualizadaEn(LocalDateTime.now());
        usuarios.save(u);
        auditoria.registrar("SISTEMA", "SEGURIDAD", "CREAR_SUPERADMIN", null, "Cuenta de plataforma '" + username + "' creada al iniciar (contraseña " + (generada ? "generada" : "configurada") + ")");
        if (generada)
            log.warn("\n=====================================================================\n"
                    + " CUENTA DE PLATAFORMA CREADA\n usuario: {}\n contraseña temporal: {}\n Se muestra una sola vez; deberá cambiarla al primer ingreso.\n"
                    + "=====================================================================", username, clave);
        else log.info("Cuenta de plataforma '{}' creada con la contraseña configurada en app.superadmin.password", username);
    }
}
