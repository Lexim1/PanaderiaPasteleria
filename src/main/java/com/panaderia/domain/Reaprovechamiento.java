package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
@Entity @Getter @Setter
public class Reaprovechamiento extends RegistroEmpresa {
    @ManyToOne(optional=false) private Sobrante sobrante;
    @ManyToOne(optional=false) private Producto producto;
    @ManyToOne private ConfiguracionOperativa almacen;
    private int cantidadOrigen,cantidadResultado;
    @Column(length=255,nullable=false) private String motivo;
    private String usuario;
}
