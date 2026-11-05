package com.panaderia.domain;
import jakarta.persistence.*; import lombok.*; import java.math.BigDecimal;
@Entity @Getter @Setter @NoArgsConstructor
public class DetallePedido { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @ManyToOne(optional=false) private Pedido pedido; @ManyToOne(optional=false) private Producto producto; private int cantidad; private BigDecimal precioUnitario,subtotal; }
