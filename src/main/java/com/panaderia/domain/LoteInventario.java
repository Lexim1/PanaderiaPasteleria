package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_lote_existencia", columnNames={"existencia_id","codigo"}),
        indexes=@Index(name="ix_lote_vencimiento", columnList="existencia_id,vencimiento"))
@org.hibernate.annotations.Check(constraints="cantidad >= 0")
public class LoteInventario extends RegistroEmpresa {
    @ManyToOne(optional=false) @JoinColumn(nullable=false) private ExistenciaAlmacen existencia;
    @Column(nullable=false,length=60) private String codigo;
    @Column(nullable=false) private LocalDate vencimiento;
    @Column(nullable=false,precision=14,scale=3) private BigDecimal cantidad=BigDecimal.ZERO;
}
