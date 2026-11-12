package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;

/** Historial de accesos de los usuarios de una empresa (RF-US-05). */
@Entity @Getter @Setter @NoArgsConstructor
public class AccesoUsuario extends RegistroEmpresa {
    public enum Evento { INGRESO, INGRESO_FALLIDO, CIERRE_SESION, BLOQUEO, DESBLOQUEO, CLAVE_CAMBIADA, CLAVE_RECUPERADA, RECUPERACION_SOLICITADA, CORREO_VERIFICADO }

    @Column(nullable = false, length = 100) private String usuario;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private Evento evento;
    @Column(length = 60) private String ip;
    @Column(length = 500) private String detalle;
}
