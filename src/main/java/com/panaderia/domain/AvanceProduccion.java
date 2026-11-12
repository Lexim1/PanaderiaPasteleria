package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity @Getter @Setter
public class AvanceProduccion extends RegistroEmpresa {
    @JsonIgnore @ManyToOne(fetch=FetchType.LAZY,optional=false) private OrdenProduccion orden;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private OrdenProduccion.Estado anterior,estado;
    @Column(nullable=false,length=100) private String usuario;
    @Column(length=2000) private String observaciones;
}
