package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class Merma extends RegistroEmpresa {
@ManyToOne private Producto producto;
@ManyToOne private Insumo insumo;
@JsonIgnore @ManyToOne private OrdenProduccion orden;
@Column(precision=14,scale=3) private BigDecimal cantidad;
private String motivo,destino,usuario;
}
