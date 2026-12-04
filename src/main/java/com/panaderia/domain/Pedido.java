package com.panaderia.domain;
import jakarta.persistence.*; import lombok.*; import java.math.BigDecimal; import java.time.*; import java.util.*;
@Entity @Getter @Setter @NoArgsConstructor
public class Pedido { public enum Modalidad { LOCAL,ENCARGO,DELIVERY } public enum Estado { PENDIENTE,CONFIRMADO,EN_PREPARACION,LISTO,ENTREGADO,CANCELADO }
@ManyToOne private ConfiguracionOperativa sucursal;
@com.fasterxml.jackson.annotation.JsonIgnore @ManyToOne private Venta venta;
public Long getVentaId(){return venta==null?null:venta.getId();}
@ManyToOne private ConfiguracionOperativa almacen;
private Boolean reservaActiva;
@Column(length=80) private String reservaReferencia;
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @ManyToOne(optional=false) private Empresa empresa; private String nombreCliente,contacto,direccionEntrega; @Column(length=2000) private String personalizacion; private String motivoReprogramacion; @Column(precision=14,scale=2) private BigDecimal anticipo=BigDecimal.ZERO; @Enumerated(EnumType.STRING) private Modalidad modalidad; private LocalDateTime fechaEntrega; @Enumerated(EnumType.STRING) private Estado estado=Estado.PENDIENTE; private BigDecimal total=BigDecimal.ZERO; @ManyToOne private Usuario usuario; private LocalDateTime fechaCreacion=LocalDateTime.now(); @OneToMany(mappedBy="pedido",cascade=CascadeType.ALL,orphanRemoval=true) private List<DetallePedido> detalles=new ArrayList<>(); }
