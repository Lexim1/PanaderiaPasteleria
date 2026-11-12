package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Entity @Getter @Setter
@Table(uniqueConstraints={
        @UniqueConstraint(name="uk_existencia_producto", columnNames={"almacen_id","producto_id"}),
        @UniqueConstraint(name="uk_existencia_insumo", columnNames={"almacen_id","insumo_id"})
}, indexes=@Index(name="ix_existencia_empresa", columnList="empresa_id"))
@org.hibernate.annotations.Check(constraints="(producto_id IS NULL) <> (insumo_id IS NULL) AND cantidad >= 0")
public class ExistenciaAlmacen extends RegistroEmpresa {
    @ManyToOne(optional=false) @JoinColumn(nullable=false) private ConfiguracionOperativa almacen;
    @ManyToOne private Producto producto;
    @ManyToOne private Insumo insumo;
    @Column(nullable=false, precision=14, scale=3) private BigDecimal cantidad = BigDecimal.ZERO;
}
