package com.panaderia.controller.api;

import com.panaderia.security.TokenService;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Autenticación")
@RequiredArgsConstructor
public class TokenApi {
    private final AuthenticationManager autenticacion;
    private final TokenService tokens;

    public record Credenciales(@NotBlank @Size(max=100) String username,
                               @NotBlank @Size(max=72) String password) {}

    @PostMapping("/token")
    @SecurityRequirements
    public ResponseEntity<TokenService.Respuesta> token(@Valid @RequestBody Credenciales datos,
                                                        HttpServletRequest request) {
        var solicitud = UsernamePasswordAuthenticationToken.unauthenticated(datos.username(), datos.password());
        solicitud.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        var identidad = autenticacion.authenticate(solicitud);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tokens.emitir(identidad.getName()));
    }
}
