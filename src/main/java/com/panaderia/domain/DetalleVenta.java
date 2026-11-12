package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class DetalleVenta extends RegistroEmpresa {
@JsonIgnore @ManyToOne(optional=false) private Venta venta;
@ManyToOne(optional=false) private Producto producto;
private int cantidad;
@Column(length=330) private String nombreVendido;
@Column(precision=14,scale=2) private BigDecimal precioUnitario,subtotal;
}
