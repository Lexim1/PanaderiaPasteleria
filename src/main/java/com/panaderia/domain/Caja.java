package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class Caja extends RegistroEmpresa {
@ManyToOne(optional=false) private ConfiguracionOperativa sucursal;
@ManyToOne(optional=false) private ConfiguracionOperativa turno;
private String usuario;
private LocalDateTime cierre;
@Column(precision=14,scale=2) private BigDecimal fondoInicial,saldoEsperado,saldoContado,diferencia;
private String observacion;
}
