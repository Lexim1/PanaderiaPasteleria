package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.*;
@Entity @Getter @Setter
public class DevolucionVenta extends RegistroEmpresa {
    public enum Destino { REINTEGRO, MERMA, DONACION, DESCARTE }
    @ManyToOne(optional=false) private Venta venta;
    @ManyToOne private Caja caja;
    @ManyToOne private ConfiguracionOperativa medio;
    @Column(nullable=false,length=255) private String motivo;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Destino destino;
    @Column(nullable=false,precision=14,scale=2) private BigDecimal importe,reembolsado;
    private String usuario,referencia;
    @OneToMany(mappedBy="devolucion",cascade=CascadeType.ALL) private List<DetalleDevolucion> detalles=new ArrayList<>();
}
