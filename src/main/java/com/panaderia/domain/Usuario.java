package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Table(name = "usuarios") @Getter @Setter @NoArgsConstructor
public class Usuario {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    /** Nulo únicamente para el SUPERADMIN de la plataforma, que no pertenece a ninguna empresa. */
    @ManyToOne private Empresa empresa;
    @Column(nullable = false, unique = true) private String username;
    @Column(nullable = false) @com.fasterxml.jackson.annotation.JsonIgnore private String password;
    private String nombres;
    private String apellidos;
    @Enumerated(EnumType.STRING) @Column(length = 30) private Rol rol;
    private boolean cambioClavePendiente = false;
    private boolean activo = true;
    /** Administrador principal de la empresa: único autorizado a solicitar la baja del servicio (RF-PL-05). */
    private boolean principal = false;
    @Column(length = 150) private String correoRecuperacion;
    private boolean correoVerificado = false;
    /** Si es true, no se habilitan los módulos operativos hasta verificar el correo de recuperación (RF-AL-04). */
    private boolean requiereCorreo = false;
    private int intentosFallidos = 0;
    private LocalDateTime bloqueadoHasta;
    private LocalDateTime ultimoAcceso;
    private LocalDateTime claveActualizadaEn;

    public enum Rol { SUPERADMIN, ADMIN, CAJERO, PRODUCCION, PANADERO, ALMACEN, COMPRADOR, REPARTIDOR }

    public boolean isSuperadmin() {
        return rol == Rol.SUPERADMIN;
    }

    /** El personal depende del administrador de su empresa para definir sus credenciales. */
    public boolean claveAdministrada() {
        return rol != null && rol != Rol.ADMIN && rol != Rol.SUPERADMIN;
    }

    public boolean estaBloqueado() {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(LocalDateTime.now());
    }
}
