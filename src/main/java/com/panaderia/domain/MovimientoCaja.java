package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class MovimientoCaja extends RegistroEmpresa {
@JsonIgnore @ManyToOne(optional=false) private Caja caja;
public enum Tipo { INGRESO, EGRESO }
@Enumerated(EnumType.STRING) private Tipo tipo;
@Column(precision=14,scale=2) private BigDecimal monto;
private String motivo,usuario;
}
