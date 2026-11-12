package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/** Registro de correos emitidos. No guarda el cuerpo: puede contener códigos o contraseñas temporales. */
@Entity @Getter @Setter @NoArgsConstructor
public class NotificacionCorreo {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private String destino;
    @Column(nullable = false) private String asunto;
    @Column(nullable = false, length = 20) private String estado;
    @Column(nullable = false) private LocalDateTime creado = LocalDateTime.now();
}
