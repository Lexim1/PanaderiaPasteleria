package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.util.ArrayList;
import java.util.List;

@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_recepcion_solicitud",columnNames={"compra_id","solicitud_id"}))
public class RecepcionCompra extends RegistroEmpresa {
    @ManyToOne(optional=false) @com.fasterxml.jackson.annotation.JsonIgnore private Compra compra;
    @ManyToOne private ConfiguracionOperativa almacen;
    @Column(nullable=false,length=100) private String usuario;
    @Column(length=36) private String solicitudId;
    @com.fasterxml.jackson.annotation.JsonIgnore @Column(length=64) private String huella;
    @OneToMany(mappedBy="recepcion",cascade=CascadeType.ALL) private List<DetalleRecepcionCompra> items = new ArrayList<>();
}
