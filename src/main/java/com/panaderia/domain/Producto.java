package com.panaderia.domain;
import jakarta.persistence.*; import lombok.*; import java.math.BigDecimal; import java.time.LocalDateTime;
@Entity @Getter @Setter @NoArgsConstructor @Table(uniqueConstraints=@UniqueConstraint(columnNames={"empresa_id","codigo"}))
public class Producto { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @ManyToOne(optional=false) private Empresa empresa; @Column(nullable=false) private String codigo,nombre; private String categoria,unidadVenta; @Column(nullable=false,precision=12,scale=2) private BigDecimal precio; private int stock; private boolean activo=true; private LocalDateTime fechaCreacion=LocalDateTime.now(); }
