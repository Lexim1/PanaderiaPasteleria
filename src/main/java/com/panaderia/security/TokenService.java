package com.panaderia.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.panaderia.repository.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class TokenService {
    private static final String EMISOR = "panaderia-pasteleria";
    private static final String AUDIENCIA = "panaderia-api";
    private final UsuarioRepository usuarios;
    private final UsuarioDetailsService detalles;
    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;
    private final long minutos;

    public TokenService(UsuarioRepository usuarios, UsuarioDetailsService detalles,
                        @Value("${app.jwt.secret:}") String secreto,
                        @Value("${app.jwt.minutos:60}") long minutos) {
        this.usuarios = usuarios;
        this.detalles = detalles;
        if (minutos < 1 || minutos > 1440) throw new IllegalArgumentException("La duración del token debe estar entre 1 y 1440 minutos");
        this.minutos = minutos;
        byte[] clave;
        if (secreto.isBlank()) {
            clave = new byte[32];
            new SecureRandom().nextBytes(clave);
        } else {
            clave = Base64.getDecoder().decode(secreto.trim());
            if (clave.length < 32) throw new IllegalArgumentException("APP_JWT_SECRET requiere al menos 32 bytes codificados en Base64");
        }
        var key = new SecretKeySpec(clave, "HmacSHA256");
        encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(EMISOR));
    }

    public record Respuesta(String access_token, String token_type, long expires_in, String usuario, String rol) {}

    public JwtDecoder decoder() { return decoder; }

    @Transactional(readOnly = true)
    public Respuesta emitir(String username) {
        var usuario = usuarios.findByUsername(username).orElseThrow(() -> new BadCredentialsException("Cuenta sin acceso"));
        Instant ahora = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(EMISOR).audience(List.of(AUDIENCIA))
                .subject(username).issuedAt(ahora).expiresAt(ahora.plusSeconds(minutos * 60))
                .id(UUID.randomUUID().toString()).claim("credencial", huella(usuario.getPassword())).build();
        var parametros = JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims);
        return new Respuesta(encoder.encode(parametros).getTokenValue(), "Bearer", minutos * 60,
                username, usuario.getRol().name());
    }

    @Transactional(readOnly = true)
    public AbstractAuthenticationToken autenticar(Jwt jwt) {
        if (jwt.getSubject() == null || jwt.getSubject().isBlank() || jwt.getAudience() == null
                || !jwt.getAudience().contains(AUDIENCIA)) throw new BadCredentialsException("Token de otra aplicación");
        var datos = detalles.loadUserByUsername(jwt.getSubject());
        new AccountStatusUserDetailsChecker().check(datos);
        String credencial = jwt.getClaimAsString("credencial");
        if (credencial == null || !MessageDigest.isEqual(huella(datos.getPassword()).getBytes(StandardCharsets.UTF_8),
                credencial.getBytes(StandardCharsets.UTF_8))) {
            throw new BadCredentialsException("La contraseña cambió. Obtenga un token nuevo");
        }
        return new JwtAuthenticationToken(jwt, datos.getAuthorities(), datos.getUsername());
    }

    private static String huella(String password) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(password.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
