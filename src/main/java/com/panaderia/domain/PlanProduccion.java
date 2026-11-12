package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_plan_turno",columnNames={"empresa_id","fecha","sucursal_id","turno_id"}))
public class PlanProduccion extends RegistroEmpresa {
    public enum Estado { BORRADOR, APROBADO }
    @Column(nullable=false) private LocalDate fecha;
    @ManyToOne(optional=false) private ConfiguracionOperativa sucursal;
    @ManyToOne(optional=false) private ConfiguracionOperativa turno;
    @ManyToOne(optional=false) private ConfiguracionOperativa almacenOrigen;
    @ManyToOne(optional=false) private ConfiguracionOperativa almacenDestino;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=15) private Estado estado=Estado.BORRADOR;
    private String aprobadoPor;
    private LocalDateTime aprobadoEn;
    @OneToMany(mappedBy="plan",cascade=CascadeType.ALL,orphanRemoval=true) private List<DetallePlanProduccion> lineas=new ArrayList<>();
}
