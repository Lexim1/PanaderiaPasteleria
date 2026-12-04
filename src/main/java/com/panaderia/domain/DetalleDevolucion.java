package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter
public class DetalleDevolucion extends RegistroEmpresa {
    @JsonIgnore @ManyToOne(optional=false) private DevolucionVenta devolucion;
    @ManyToOne(optional=false) private Producto producto;
    private int cantidad;
}
