package com.panaderia.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Lob;
import jakarta.persistence.OneToOne;
import jakarta.persistence.JoinColumn;
import lombok.Getter;
import lombok.Setter;

@Entity @Getter @Setter
public class ImagenProducto extends RegistroEmpresa {
    @OneToOne(optional=false) @JoinColumn(nullable=false, unique=true) private Producto producto;
    @Column(nullable=false, length=20) private String tipoMime;
    @Lob @Column(nullable=false, columnDefinition="MEDIUMBLOB") private byte[] contenido;
}
