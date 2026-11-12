package com.panaderia.domain;
import jakarta.persistence.*;import lombok.*;import java.math.BigDecimal;
@Entity @Getter @Setter @NoArgsConstructor
public class HistorialPrecio extends RegistroEmpresa {
 @ManyToOne(optional=false) private Producto producto;
 @Column(precision=12,scale=2) private BigDecimal anterior,nuevo;
 private String motivo,usuario;
}
