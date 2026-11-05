package com.panaderia.domain;
import jakarta.persistence.*; import lombok.*; import java.math.BigDecimal; import java.time.LocalDateTime;
@Entity @Getter @Setter @NoArgsConstructor
public class MovimientoInsumo { public enum Tipo { ENTRADA,SALIDA,AJUSTE } @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @ManyToOne(optional=false) private Insumo insumo; @Enumerated(EnumType.STRING) private Tipo tipo; private BigDecimal cantidad; private String motivo; @ManyToOne private Usuario usuario; private LocalDateTime fecha=LocalDateTime.now(); }
