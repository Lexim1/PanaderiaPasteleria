package com.panaderia.domain;
import jakarta.persistence.*;import lombok.*;import java.math.BigDecimal;
@Entity @Getter @Setter @NoArgsConstructor
@Table(uniqueConstraints=@UniqueConstraint(columnNames={"empresa_id","origen_id","destino_id"}))
public class ConversionUnidad extends RegistroEmpresa {
 @ManyToOne(optional=false) private ConfiguracionOperativa origen;
 @ManyToOne(optional=false) private ConfiguracionOperativa destino;
 @Column(precision=18,scale=6,nullable=false) private BigDecimal factor;
}
