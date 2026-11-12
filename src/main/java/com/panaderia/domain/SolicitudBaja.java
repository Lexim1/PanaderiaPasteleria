package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/** Solicitud de baja del servicio presentada por el administrador principal (RF-PL-05) y su resolución (RF-PL-07). */
@Entity @Getter @Setter @NoArgsConstructor
public class SolicitudBaja extends RegistroEmpresa {
    public enum Estado { PENDIENTE, PROCESADA, RETIRADA }

    @Column(nullable = false) private String solicitadaPor;
    @Column(length = 500) private String motivo;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Estado estado = Estado.PENDIENTE;
    private String procesadaPor;
    private LocalDateTime procesadaEn;
    @Enumerated(EnumType.STRING) @Column(length = 30) private EstadoEmpresa estadoFinal;
    @Column(length = 500) private String comentarioProceso;
}
