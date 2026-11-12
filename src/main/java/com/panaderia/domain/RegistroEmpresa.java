package com.panaderia.domain;
import jakarta.persistence.*;import lombok.*;import java.time.*;import com.fasterxml.jackson.annotation.JsonIgnore;
@MappedSuperclass @Getter @Setter
public abstract class RegistroEmpresa {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @JsonIgnore @ManyToOne(optional=false) @JoinColumn(nullable=false) private Empresa empresa;
 @Version @JsonIgnore private long version;
 @Column(nullable=false,updatable=false) private LocalDateTime creado=LocalDateTime.now();
 @Column(nullable=false) private boolean activo=true;
}
