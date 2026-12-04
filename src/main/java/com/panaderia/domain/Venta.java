package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor
@Table(uniqueConstraints=@UniqueConstraint(name="uk_venta_solicitud_pos", columnNames={"empresa_id","solicitud_pos"}))
public class Venta extends RegistroEmpresa {
public enum Estado { CONFIRMADA, ANULADA }
@ManyToOne private Cliente cliente;
@ManyToOne(optional=false) private ConfiguracionOperativa sucursal;
@ManyToOne private ConfiguracionOperativa almacen;
@ManyToOne(optional=false) private ConfiguracionTributaria tributacion;
@Enumerated(EnumType.STRING) private Estado estado=Estado.CONFIRMADA;
@Column(precision=14,scale=2) private BigDecimal subtotal,descuento,baseImponible,impuesto,total,pagado=BigDecimal.ZERO;
private String usuario,motivoDescuento,motivoAnulacion;
private boolean credito;
private LocalDate vencimiento;
@Column(precision=14,scale=2) private BigDecimal devuelto=BigDecimal.ZERO;
@Column(length=36, name="solicitud_pos") private String solicitudPos;
@com.fasterxml.jackson.annotation.JsonIgnore @Column(length=64) private String huellaPos;
@Column(precision=14,scale=2) private BigDecimal efectivoRecibido,vuelto;
@OneToMany(mappedBy="venta",cascade=CascadeType.ALL) private List<DetalleVenta> detalles=new ArrayList<>();
}
