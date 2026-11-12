package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class ConfiguracionTributaria extends RegistroEmpresa {
@Column(precision=7,scale=4) private BigDecimal porcentaje;
private boolean incluido;
private LocalDateTime vigenteDesde;
@Column(nullable=false) private String motivo,usuario;
}
