package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.RoundingMode;

@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_politica_empresa",columnNames="empresa_id"))
public class PoliticaNegocio extends RegistroEmpresa {
    private boolean fefo=true;
    private boolean notificarPedidos=false;
    private boolean acumularDescuentos=false;
    private int decimales=2;
    @Enumerated(EnumType.STRING) private RoundingMode redondeo=RoundingMode.HALF_UP;
    @Column(length=100) private String prioridadDescuentos="PRODUCTO,PROMOCION,CUPON,GENERAL";
}
