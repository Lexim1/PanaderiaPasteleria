package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_promocion_cupon_empresa",columnNames={"empresa_id","codigo_cupon"}))
public class Promocion extends RegistroEmpresa {
    public enum Tipo { PORCENTAJE, MONTO }
    @Column(nullable=false,length=150) private String nombre;
    @Column(name="codigo_cupon",length=40) private String codigoCupon;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Tipo tipo;
    @Column(nullable=false,precision=14,scale=2) private BigDecimal valor;
    @Column(nullable=false) private LocalDate desde,hasta;
    @ManyToOne private Producto producto;
    @Column(length=255) private String categoria;
    @ManyToOne private Cliente cliente;
    @Column(precision=14,scale=2) private BigDecimal minimo=BigDecimal.ZERO;
    private int cantidadMinima=1;
    private Integer limiteUsos;
    private int usos=0;
    private int prioridad=100;
    @Column(length=20) private String dias="1,2,3,4,5,6,7";
}
