package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class Compra extends RegistroEmpresa {
public enum Estado { SOLICITUD, ORDENADA, PARCIAL, RECIBIDA, CANCELADA }
@ManyToOne(optional=false) private Proveedor proveedor;
@ManyToOne private ConfiguracionOperativa almacen;
@Enumerated(EnumType.STRING) private Estado estado=Estado.SOLICITUD;
private String motivo;
private LocalDate fechaEsperada;
@Column(precision=14,scale=2) private BigDecimal total=BigDecimal.ZERO,pagado=BigDecimal.ZERO;
@Column(precision=14,scale=2) private BigDecimal totalAceptado;
@OneToMany(mappedBy="compra",cascade=CascadeType.ALL,orphanRemoval=true) private List<DetalleCompra> detalles=new ArrayList<>();

public BigDecimal getSaldo() {
    if (totalAceptado != null) return totalAceptado.subtract(pagado);
    return estado == Estado.RECIBIDA ? total.subtract(pagado) : BigDecimal.ZERO;
}
}
