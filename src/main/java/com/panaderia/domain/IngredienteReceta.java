package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class IngredienteReceta extends RegistroEmpresa {
@JsonIgnore @ManyToOne(optional=false) private Receta receta;
@ManyToOne(optional=false) private Insumo insumo;
@Column(precision=14,scale=3,nullable=false) private BigDecimal cantidad;
}
