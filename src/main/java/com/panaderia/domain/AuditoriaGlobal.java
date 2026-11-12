package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;
import java.time.LocalDateTime;

/** Auditoría de la plataforma (RF-PL-04). Inmutable: los módulos operativos no pueden modificarla (RNF-09). */
@Entity @Immutable @Getter @Setter @NoArgsConstructor
@Table(indexes = {@Index(columnList = "empresaId"), @Index(columnList = "creado")})
public class AuditoriaGlobal {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, updatable = false) private LocalDateTime creado = LocalDateTime.now();
    @Column(nullable = false, updatable = false, length = 100) private String usuario;
    @Column(nullable = false, updatable = false, length = 60) private String accion;
    @Column(updatable = false, length = 40) private String categoria;
    @Column(updatable = false) private Long empresaId;
    @Column(updatable = false) private String empresaNombre;
    @Column(updatable = false, length = 2000) private String detalle;
}
