package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Getter @Setter @NoArgsConstructor
public class Empresa {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private String ruc;
    @Column(nullable = false) private String razonSocial;
    private String nombreComercial;
    /** Indicador operativo derivado de {@link #estadoEmpresa}; lo consultan el login y los permisos. Use {@link #aplicarEstado}. */
    private boolean estado = true;
    @Enumerated(EnumType.STRING) @Column(length = 30) private EstadoEmpresa estadoEmpresa = EstadoEmpresa.ACTIVA;
    @Column(length = 500) private String motivoEstado;
    private LocalDateTime creadaEn;
    private LocalDateTime estadoActualizadoEn;

    public EstadoEmpresa getEstadoEmpresa() {
        return estadoEmpresa != null ? estadoEmpresa : (estado ? EstadoEmpresa.ACTIVA : EstadoEmpresa.DESACTIVADA);
    }

    public void aplicarEstado(EstadoEmpresa nuevo, String motivo) {
        this.estadoEmpresa = nuevo;
        this.estado = nuevo.isOperativa();
        this.motivoEstado = motivo;
        this.estadoActualizadoEn = LocalDateTime.now();
    }
}
