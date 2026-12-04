package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor @Table(uniqueConstraints=@UniqueConstraint(columnNames={"serie_id","numero"}))
public class Comprobante extends RegistroEmpresa {
@ManyToOne(optional=false) @JoinColumn(unique=true) private Venta venta;
@ManyToOne(optional=false) private SerieComprobante serie;
private long numero;
private String estado="EMITIDO_LOCAL",motivoAnulacion,usuario;
private String clienteNombre,clienteDocumento;
@Column(precision=14,scale=2) private BigDecimal subtotal,descuento,baseImponible,impuesto,total;
// Fotografía de los datos al emitir: posteriores cambios de catálogo o cliente no la modifican.
private String emisorRuc,emisorNombre,emisorComercial,sucursalNombre,emisorDireccion,clienteDireccion;
@Column(length=64) private String huellaContenido;
@ElementCollection(fetch=FetchType.EAGER) @CollectionTable(name="detalle_comprobante",joinColumns=@JoinColumn(name="comprobante_id"))
@OrderColumn(name="posicion") private List<LineaComprobante> lineas=new ArrayList<>();
}
