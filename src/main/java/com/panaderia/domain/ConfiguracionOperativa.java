package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor @Table(uniqueConstraints=@UniqueConstraint(columnNames={"empresa_id","tipo","nombre"}))
public class ConfiguracionOperativa extends RegistroEmpresa {
public enum Tipo { SUCURSAL, ALMACEN, UNIDAD, TURNO, MEDIO_PAGO, CATEGORIA, ZONA_DELIVERY, RECURSO }
@Enumerated(EnumType.STRING) @Column(nullable=false) private Tipo tipo;
@Column(nullable=false,length=100) private String nombre;
private String abreviatura,clase,direccion;
@ManyToOne private ConfiguracionOperativa sucursal;
private LocalTime horaInicio,horaFin;
private boolean requiereReferencia;
private Integer capacidadParalela;
/** Solo SUCURSAL: la sucursal ofrece entregas a domicilio (RF-DE-01). */
private boolean deliveryHabilitado;
/** Solo ZONA_DELIVERY: costo de envío de la zona (RF-DE-02). */
@Column(precision=14,scale=2) private BigDecimal tarifa;
}
