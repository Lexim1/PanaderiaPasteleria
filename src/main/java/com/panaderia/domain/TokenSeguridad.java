package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/** Código de un solo uso (verificar correo / recuperar contraseña). Solo se guarda el hash del código. */
@Entity @Getter @Setter @NoArgsConstructor
public class TokenSeguridad {
    public enum Tipo { VERIFICAR_CORREO, RECUPERAR_CLAVE }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional = false) private Usuario usuario;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private Tipo tipo;
    @Column(nullable = false, length = 64) private String codigoHash;
    /** Correo al que se envió el código: al verificar se activa exactamente este correo. */
    @Column(length = 150) private String correo;
    @Column(nullable = false) private LocalDateTime creado = LocalDateTime.now();
    @Column(nullable = false) private LocalDateTime expira;
    private boolean usado = false;
    private int intentos = 0;
}
