package com.panaderia.domain;
import jakarta.persistence.*; import lombok.*; import java.math.BigDecimal; import java.time.LocalDateTime;
@Entity @Getter @Setter @NoArgsConstructor @Table(uniqueConstraints=@UniqueConstraint(columnNames={"empresa_id","codigo"}))
public class Producto {
    public enum Tipo { ELABORADO, REVENTA }

    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @com.fasterxml.jackson.annotation.JsonIgnore @ManyToOne(optional=false) private Empresa empresa;
    @Column(nullable=false) private String codigo,nombre;
    private String categoria,unidadVenta;
    @com.fasterxml.jackson.annotation.JsonIgnore @ManyToOne private ConfiguracionOperativa unidadVentaRegistro;
    @Column(nullable=false,precision=12,scale=2) private BigDecimal precio;
    @Enumerated(EnumType.STRING) private Tipo tipo=Tipo.ELABORADO;
    private Integer vidaUtilDias;
    private int stock;
    private boolean activo=true;
    private LocalDateTime fechaCreacion=LocalDateTime.now();

    @com.fasterxml.jackson.annotation.JsonIgnore @ManyToOne(fetch=FetchType.LAZY) private Producto productoPadre;
    @com.fasterxml.jackson.annotation.JsonIgnore @ManyToOne(fetch=FetchType.LAZY) private ConfiguracionOperativa categoriaRegistro;
    @Column(length=60) private String presentacion;
    @Column(length=1000) private String descripcion;
    @Column(length=255) private String alergenos;
    private Integer stockMinimo;
    private boolean controlaLote;

    public String etiqueta() {
        return presentacion == null || presentacion.isBlank() ? nombre : nombre + " · " + presentacion;
    }
}
