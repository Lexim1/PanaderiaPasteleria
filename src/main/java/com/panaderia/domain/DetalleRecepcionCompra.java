package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity @Getter @Setter
public class DetalleRecepcionCompra extends RegistroEmpresa {
    @ManyToOne(optional=false) @com.fasterxml.jackson.annotation.JsonIgnore private RecepcionCompra recepcion;
    @ManyToOne(optional=false) private DetalleCompra detalle;
    @Column(nullable=false,precision=14,scale=3) private BigDecimal aceptada,rechazada;
    private String motivoRechazo;
    @Column(length=60) private String lote;
    private LocalDate vencimiento;
}
