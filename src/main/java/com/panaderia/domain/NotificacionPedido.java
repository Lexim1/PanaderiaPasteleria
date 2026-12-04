package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
@Entity @Getter @Setter
public class NotificacionPedido extends RegistroEmpresa {
    @ManyToOne(optional=false) private Pedido pedido;
    private String contacto;
    @Column(length=1000,nullable=false) private String mensaje;
    private boolean leida;
    private String canal="PANEL",estado="REGISTRADA";
    private String correoEstado="NO_SOLICITADO";
    private int correoIntentos;
    private java.time.LocalDateTime correoProximoIntento,correoAceptadoEn;
}
