package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_entrega_pedido",columnNames="pedido_id"))
public class Entrega extends RegistroEmpresa {
    public enum Estado { ASIGNADA, EN_RUTA, ENTREGADA, FALLIDA, CANCELADA }
    @ManyToOne(optional=false) private Pedido pedido;
    @ManyToOne(optional=false) private Usuario repartidor;
    @Enumerated(EnumType.STRING) @Column(nullable=false) private Estado estado=Estado.ASIGNADA;
    @Column(length=150) private String ruta;
    @Column(length=500) private String observaciones,resultado;
    private LocalDateTime salida,confirmada;
    private String receptor,asignadoPor;
}
