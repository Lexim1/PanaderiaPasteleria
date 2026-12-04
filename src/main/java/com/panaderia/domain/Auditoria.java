package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class Auditoria extends RegistroEmpresa {
@Column(nullable=false) private String usuario,modulo,accion;
private Long registroId;
@Column(length=2000) private String detalle;
@JsonIgnore @Column(columnDefinition="longtext") private String estadoAnterior,estadoActual;
}
