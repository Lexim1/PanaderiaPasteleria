package com.panaderia.dto;
import jakarta.validation.constraints.*;import java.math.BigDecimal;
public record InsumoApiEntrada(@NotBlank(message="El código es obligatorio") String codigo,@NotBlank(message="El nombre es obligatorio") String nombre,@NotBlank(message="La unidad de medida es obligatoria") String unidadMedida,@NotNull(message="El stock actual es obligatorio") @PositiveOrZero(message="no puede ser negativo") BigDecimal stockActual,@NotNull(message="El stock mínimo es obligatorio") @PositiveOrZero(message="no puede ser negativo") BigDecimal stockMinimo,Boolean activo){}
