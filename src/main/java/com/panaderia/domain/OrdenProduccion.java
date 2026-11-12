package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class OrdenProduccion extends RegistroEmpresa {
public enum Estado { PENDIENTE, EN_PROCESO, PAUSADA, FINALIZADA, CANCELADA, INCIDENCIA }
@ManyToOne(optional=false) private Receta receta;
@JsonIgnore @ManyToOne private Usuario trabajador;
@ManyToOne private ConfiguracionOperativa sucursal;
@ManyToOne private ConfiguracionOperativa almacenOrigen;
@ManyToOne private ConfiguracionOperativa almacenDestino;
@ManyToOne private ConfiguracionOperativa equipo;
@JsonIgnore @OneToOne @JoinColumn(unique=true) private DetallePlanProduccion lineaPlan;
@JsonIgnore @ManyToOne private Pedido pedido;
private int cantidad,conforme,defectuosa;
@Enumerated(EnumType.STRING) private Estado estado=Estado.PENDIENTE;
private LocalDate fecha;
private LocalDateTime finalizada;
private String responsable,recurso;
@Column(length=2000) private String observaciones;
@OneToMany(mappedBy="orden",cascade=CascadeType.ALL) private List<ConsumoProduccion> consumos=new ArrayList<>();

public Long getTrabajadorId() { return trabajador == null ? null : trabajador.getId(); }
public Long getPlanId() { return lineaPlan == null ? null : lineaPlan.getPlan().getId(); }
public Long getPedidoId() { return pedido == null ? null : pedido.getId(); }
}
