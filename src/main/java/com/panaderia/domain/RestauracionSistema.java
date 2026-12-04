package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;
@Entity @Getter @Setter
public class RestauracionSistema {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(optional=false) private RespaldoSistema respaldo;
    @Column(nullable=false,unique=true,length=64) private String baseDestino;
    private String usuario,estado;
    private int tablas;
    @Column(length=500) private String detalle;
    private LocalDateTime creado=LocalDateTime.now(),finalizada;
}
