package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor 
public class Cliente extends RegistroEmpresa {
@Column(nullable=false,length=150) private String nombre;
private String documento,contacto,direccion;
}
