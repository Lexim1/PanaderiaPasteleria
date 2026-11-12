package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class ConsumoProduccion extends RegistroEmpresa {
@JsonIgnore @ManyToOne(optional=false) private OrdenProduccion orden;
@ManyToOne(optional=false) private Insumo insumo;
@ManyToOne private LoteInventario lote;
@Column(precision=14,scale=3) private BigDecimal cantidad;
}
