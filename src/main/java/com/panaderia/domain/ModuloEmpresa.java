package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;

/** Habilitación de un módulo para una empresa. {@code activo=false} oculta el módulo sin borrar su historial (RF-PL-03). */
@Entity @Getter @Setter @NoArgsConstructor
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"empresa_id", "modulo"}))
public class ModuloEmpresa extends RegistroEmpresa {
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private Modulo modulo;
}
