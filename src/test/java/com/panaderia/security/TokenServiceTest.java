package com.panaderia.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.panaderia.domain.Empresa;
import com.panaderia.domain.Usuario;
import com.panaderia.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TokenServiceTest {
    private static final byte[] CLAVE_PRUEBA = "Clave unicamente para verificar tokens 2026".getBytes(StandardCharsets.UTF_8);
    private Usuario usuario;
    private TokenService tokens;
    private UsuarioRepository usuarios;

    @BeforeEach void preparar() {
        usuarios = mock(UsuarioRepository.class);
        var empresa = new Empresa();
        empresa.setEstado(true);
        usuario = new Usuario();
        usuario.setUsername("prueba");
        usuario.setPassword("hash inicial");
        usuario.setRol(Usuario.Rol.ADMIN);
        usuario.setEmpresa(empresa);
        when(usuarios.findByUsername("prueba")).thenAnswer(i -> Optional.of(usuario));
        tokens = servicio(CLAVE_PRUEBA);
    }

    private TokenService servicio(byte[] clave) {
        return new TokenService(usuarios, new UsuarioDetailsService(usuarios),
                Base64.getEncoder().encodeToString(clave), 60);
    }

    @Test void emiteTokenFirmadoConVencimiento() {
        var respuesta = tokens.emitir("prueba");
        var jwt = tokens.decoder().decode(respuesta.access_token());
        assertEquals("prueba", jwt.getSubject());
        assertEquals(3600, respuesta.expires_in());
        assertEquals("Bearer", respuesta.token_type());
        assertTrue(jwt.getExpiresAt().isAfter(Instant.now()));
    }

    @Test void rechazaFirmaDeOtraClave() {
        var otro = servicio("Otra clave unicamente para pruebas 2026".getBytes(StandardCharsets.UTF_8));
        assertThrows(JwtException.class, () -> otro.decoder().decode(tokens.emitir("prueba").access_token()));
    }

    @Test void cambioDeClaveInvalidaTokenAnterior() {
        var jwt = tokens.decoder().decode(tokens.emitir("prueba").access_token());
        usuario.setPassword("hash nuevo");
        assertThrows(BadCredentialsException.class, () -> tokens.autenticar(jwt));
    }

    @Test void usaRolActualDelUsuario() {
        var jwt = tokens.decoder().decode(tokens.emitir("prueba").access_token());
        usuario.setRol(Usuario.Rol.CAJERO);
        assertEquals(List.of("ROLE_CAJERO"), tokens.autenticar(jwt).getAuthorities().stream().map(Object::toString).toList());
    }

    @Test void bloqueoInvalidaAccesoConToken() {
        var jwt = tokens.decoder().decode(tokens.emitir("prueba").access_token());
        usuario.setBloqueadoHasta(LocalDateTime.now().plusMinutes(10));
        assertThrows(LockedException.class, () -> tokens.autenticar(jwt));
    }

    @Test void rechazaTokenVencido() {
        var encoder = new NimbusJwtEncoder(new ImmutableSecret<>(new SecretKeySpec(CLAVE_PRUEBA, "HmacSHA256")));
        var claims = JwtClaimsSet.builder().issuer("panaderia-pasteleria").subject("prueba")
                .audience(List.of("panaderia-api")).issuedAt(Instant.now().minusSeconds(4000))
                .expiresAt(Instant.now().minusSeconds(300)).build();
        var token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims));
        assertThrows(JwtException.class, () -> tokens.decoder().decode(token.getTokenValue()));
    }
}
