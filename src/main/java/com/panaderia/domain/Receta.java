package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class Receta extends RegistroEmpresa {
@ManyToOne(optional=false) private Producto producto;
private int numeroVersion;
@Column(precision=14,scale=3,nullable=false) private BigDecimal rendimiento;
private int minutos;
private Integer minutosHorneado;
@Column(length=150) private String nombre;
@Column(length=2000) private String procedimiento,recursos;
@OneToMany(mappedBy="receta",cascade=CascadeType.ALL) private List<IngredienteReceta> ingredientes=new ArrayList<>();
}
