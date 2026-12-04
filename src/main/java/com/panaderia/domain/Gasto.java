package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
@Entity @Getter @Setter
public class Gasto extends RegistroEmpresa {
    @Column(nullable=false) private LocalDate fecha;
    @Column(nullable=false,length=255) private String descripcion;
    @Column(nullable=false,length=80) private String categoria;
    @Column(nullable=false,precision=14,scale=2) private BigDecimal monto;
    @ManyToOne(optional=false) private ConfiguracionOperativa medio;
    @ManyToOne private Caja caja;
    @Column(length=255) private String referencia,motivoAnulacion;
    private String usuario;
}
