package com.panaderia.domain;
import jakarta.persistence.*; import lombok.*; import java.math.BigDecimal;
@Entity @Getter @Setter @NoArgsConstructor @Table(uniqueConstraints=@UniqueConstraint(columnNames={"empresa_id","codigo"}))
public class Insumo { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @com.fasterxml.jackson.annotation.JsonIgnore @ManyToOne(optional=false) private Empresa empresa; private String codigo,nombre,unidadMedida; @Column(precision=14,scale=3) private BigDecimal stockActual=BigDecimal.ZERO,stockMinimo=BigDecimal.ZERO; @Column(precision=14,scale=2) private BigDecimal costoUnitario=BigDecimal.ZERO; private boolean activo=true; private boolean controlaLote; }
