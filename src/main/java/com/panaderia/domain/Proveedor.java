package com.panaderia.domain;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
@Entity @Getter @Setter @NoArgsConstructor @Table(uniqueConstraints=@UniqueConstraint(columnNames={"empresa_id","documento"}))
public class Proveedor extends RegistroEmpresa {
@Column(nullable=false,length=30) private String tipoDocumento;
@Column(nullable=false,length=30) private String documento;
@Column(nullable=false,length=150) private String nombre;
private String contacto,direccion,condicionPago;
}
