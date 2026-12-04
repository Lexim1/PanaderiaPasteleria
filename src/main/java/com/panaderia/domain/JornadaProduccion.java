package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
import java.math.BigDecimal;
@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_jornada_sucursal_fecha",columnNames={"empresa_id","sucursal_id","fecha"}))
public class JornadaProduccion extends RegistroEmpresa {
    @ManyToOne(optional=false) private ConfiguracionOperativa sucursal;
    @Column(nullable=false) private LocalDate fecha;
    private int ordenes,producidas,defectuosas,sobrantes;
    @Column(precision=14,scale=3) private BigDecimal mermas;
    @Column(length=1000,nullable=false) private String observaciones;
    private String usuario;
}
