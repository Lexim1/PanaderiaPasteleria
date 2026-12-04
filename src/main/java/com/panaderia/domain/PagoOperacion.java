package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class PagoOperacion extends RegistroEmpresa {
@JsonIgnore @ManyToOne private Compra compra;
@JsonIgnore @ManyToOne private Venta venta;
@JsonIgnore @ManyToOne private Caja caja;
@ManyToOne(optional=false) private ConfiguracionOperativa medio;
@Column(precision=14,scale=2,nullable=false) private BigDecimal monto;
private String referencia,usuario;
private String conciliacion="PENDIENTE",conciliadoPor;
@Column(length=500) private String observacionConciliacion;
private LocalDateTime conciliadoEn;
}
