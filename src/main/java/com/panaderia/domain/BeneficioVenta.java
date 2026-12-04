package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_beneficio_venta",columnNames={"venta_id","promocion_id"}))
public class BeneficioVenta extends RegistroEmpresa {
    @ManyToOne(optional=false) private Venta venta;
    @ManyToOne(optional=false) private Promocion promocion;
    @Column(nullable=false,precision=14,scale=2) private BigDecimal importe;
}
