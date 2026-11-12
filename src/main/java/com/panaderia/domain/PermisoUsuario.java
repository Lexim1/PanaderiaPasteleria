package com.panaderia.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity @Getter @Setter
@Table(uniqueConstraints=@UniqueConstraint(name="uk_permiso_usuario_modulo",columnNames={"usuario_id","modulo"}))
public class PermisoUsuario extends RegistroEmpresa {
    @JsonIgnore @ManyToOne(optional=false) private Usuario usuario;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=30) private Modulo modulo;
    @Enumerated(EnumType.STRING) @Column(nullable=false,length=15) private Usuario.Rol rol;
    private boolean consultar,operar;
}
