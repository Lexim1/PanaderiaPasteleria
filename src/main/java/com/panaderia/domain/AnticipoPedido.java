package com.panaderia.domain;
import jakarta.persistence.*;import lombok.*;import java.math.BigDecimal;import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor
public class AnticipoPedido extends RegistroEmpresa {
 @JsonIgnore @ManyToOne(optional=false) private Pedido pedido;
 @ManyToOne(optional=false) private ConfiguracionOperativa medio;
 @Column(precision=14,scale=2) private BigDecimal monto;
 private String referencia,usuario;
 @ManyToOne private Caja caja;
 private boolean reembolso,aplicadoVenta;
}
