package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor @Table(uniqueConstraints=@UniqueConstraint(columnNames={"empresa_id","tipo","serie","sucursal_id"}))
public class SerieComprobante extends RegistroEmpresa {
public enum Tipo { BOLETA, FACTURA }
@Enumerated(EnumType.STRING) private Tipo tipo;
@Column(nullable=false,length=10) private String serie;
@ManyToOne(optional=false) private ConfiguracionOperativa sucursal;
private long siguiente=1;
}
