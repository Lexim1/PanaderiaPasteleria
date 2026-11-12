package com.panaderia.dto;
import jakarta.validation.constraints.*;import java.math.BigDecimal;
public record ProductoApiEntrada(@NotBlank(message="El código es obligatorio") String codigo,@NotBlank(message="El nombre es obligatorio") String nombre,String categoria,String unidadVenta,@NotNull(message="El precio es obligatorio") @DecimalMin(value="0.01",message="debe ser mayor que 0") BigDecimal precio,Boolean activo,String motivoPrecio){}
