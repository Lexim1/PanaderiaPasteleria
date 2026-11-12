package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Entity @Getter @Setter
@Table(indexes={
        @Index(name="ix_mov_existencia_empresa", columnList="empresa_id,creado"),
        @Index(name="ix_mov_existencia_referencia", columnList="empresa_id,referencia")
})
public class MovimientoExistencia extends RegistroEmpresa {
    public enum Tipo { INICIAL, ENTRADA, SALIDA, CONSUMO, RESERVA, AJUSTE, DEVOLUCION, TRASLADO_ENTRADA, TRASLADO_SALIDA, MERMA }

    @ManyToOne(optional=false) @JoinColumn(nullable=false) private ExistenciaAlmacen existencia;
    @ManyToOne private LoteInventario lote;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=25) private Tipo tipo;
    @Column(nullable=false,precision=14,scale=3) private BigDecimal diferencia,saldo;
    @Column(nullable=false,length=255) private String motivo;
    @Column(nullable=false,length=100) private String usuario;
    @Column(length=80) private String referencia;
}
