package com.panaderia.domain;
import jakarta.persistence.*; import lombok.*;
@Entity @Table(name="usuarios") @Getter @Setter @NoArgsConstructor
public class Usuario { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @ManyToOne(optional=false) private Empresa empresa; @Column(nullable=false,unique=true) private String username; @Column(nullable=false) private String password; private String nombres; private String apellidos; @Enumerated(EnumType.STRING) private Rol rol; private boolean activo=true; public enum Rol { ADMIN, CAJERO } }
