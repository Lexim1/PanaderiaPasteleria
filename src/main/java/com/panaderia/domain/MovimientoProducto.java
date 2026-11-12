package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class MovimientoProducto extends RegistroEmpresa {
@ManyToOne(optional=false) private Producto producto;
private int cantidad,stockAnterior,stockNuevo;
private String motivo,usuario;
}
