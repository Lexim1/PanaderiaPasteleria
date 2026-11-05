package com.panaderia.domain;
import jakarta.persistence.*; import lombok.*; import java.math.BigDecimal;
@Entity @Getter @Setter @NoArgsConstructor @Table(uniqueConstraints=@UniqueConstraint(columnNames={"empresa_id","codigo"}))
public class Insumo { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @ManyToOne(optional=false) private Empresa empresa; private String codigo,nombre,unidadMedida; private BigDecimal stockActual=BigDecimal.ZERO,stockMinimo=BigDecimal.ZERO; private boolean activo=true; }
