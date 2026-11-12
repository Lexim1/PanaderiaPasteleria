package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity @Getter @Setter
public class DetallePlanProduccion extends RegistroEmpresa {
    @JsonIgnore @ManyToOne(optional=false) private PlanProduccion plan;
    @ManyToOne(optional=false) private Receta receta;
    @JsonIgnore @ManyToOne(optional=false) private Usuario trabajador;
    @ManyToOne(optional=false) private ConfiguracionOperativa equipo;
    private int cantidad;
    private long minutos;

    public Long getTrabajadorId() { return trabajador.getId(); }
    public String getResponsable() { return trabajador.getUsername(); }
}
