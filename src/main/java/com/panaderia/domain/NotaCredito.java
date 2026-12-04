package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_nota_devolucion",columnNames="devolucion_id"))
public class NotaCredito extends RegistroEmpresa {
    @ManyToOne(optional=false) private Comprobante comprobante;
    @OneToOne(optional=false) private DevolucionVenta devolucion;
    @Column(nullable=false,length=255) private String motivo;
    @Column(nullable=false,precision=14,scale=2) private BigDecimal importe;
    private String estado="EMITIDA_LOCAL",usuario;
}
