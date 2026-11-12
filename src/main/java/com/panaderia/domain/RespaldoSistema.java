package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/** Constancia de cada respaldo generado: fecha, tamaño, resultado e integridad (RF-AU-02, RF-AU-03). */
@Entity @Getter @Setter @NoArgsConstructor
public class RespaldoSistema {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false) private LocalDateTime creado = LocalDateTime.now();
    @Column(nullable = false, length = 20) private String origen;
    @Column(nullable = false, length = 100) private String usuario;
    @Column(length = 255) private String archivo;
    private long tamanoBytes;
    @Column(length = 64) private String sha256;
    @Column(nullable = false, length = 20) private String resultado;
    @Column(length = 1000) private String detalle;
    private int tablas;
    private long filas;
    private LocalDateTime verificadoEn;
    private Boolean integro;
}
