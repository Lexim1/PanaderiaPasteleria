package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
@Entity @Getter @Setter
public class Sobrante extends RegistroEmpresa {
    public enum Destino { VENTA_AUTORIZADA, REAPROVECHAMIENTO, DONACION, BAJA, DESCARTE }
    @ManyToOne(optional=false) private Producto producto;
    @ManyToOne private ConfiguracionOperativa almacen;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Destino destino;
    private int cantidad,utilizada;
    @Column(nullable=false) private LocalDate fecha,limiteUso;
    @Column(nullable=false,length=255) private String motivo;
    private String usuario;
}
