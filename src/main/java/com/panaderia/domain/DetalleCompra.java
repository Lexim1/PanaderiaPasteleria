package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class DetalleCompra extends RegistroEmpresa {
@JsonIgnore @ManyToOne(optional=false) private Compra compra;
@ManyToOne(optional=false) private Insumo insumo;
@Column(precision=14,scale=3) private BigDecimal cantidad,recibida,rechazada;
@Column(precision=14,scale=2) private BigDecimal costoUnitario,subtotal;

public BigDecimal getPendiente() {
    if (compra.getEstado() == Compra.Estado.RECIBIDA && recibida == null) return BigDecimal.ZERO;
    return cantidad.subtract(recibida == null ? BigDecimal.ZERO : recibida)
            .subtract(rechazada == null ? BigDecimal.ZERO : rechazada);
}
}
