package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Embeddable @Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class LineaComprobante {
    private Long productoId;
    private String codigo;
    @Column(length=330) private String descripcion;
    private String unidad;
    private int cantidad;
    @Column(precision=14,scale=2) private BigDecimal precioUnitario,importe;
}
