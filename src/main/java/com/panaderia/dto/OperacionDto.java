package com.panaderia.dto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import com.panaderia.domain.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;

public final class OperacionDto {
 private OperacionDto(){}
 public record CantidadConversion(@NotNull @PositiveOrZero @Digits(integer=12,fraction=6) BigDecimal cantidad){}
 public record ClienteEntrada(@NotBlank @Size(max=150) String nombre,@Size(max=30) String documento,@Size(max=150) String contacto,@Size(max=255) String direccion,boolean activo){}
 public record ProveedorEntrada(@NotBlank @Size(max=30) String tipoDocumento,@NotBlank @Size(max=30) String documento,@NotBlank @Size(max=150) String nombre,@Size(max=150) String contacto,@Size(max=255) String direccion,@Size(max=150) String condicionPago,boolean activo){}
 public record ConfigEntrada(@NotNull ConfiguracionOperativa.Tipo tipo,@NotBlank @Size(max=100) String nombre,String abreviatura,String clase,String direccion,Long sucursalId,LocalTime horaInicio,LocalTime horaFin,Boolean requiereReferencia,boolean activo,@PositiveOrZero @Digits(integer=9,fraction=2) BigDecimal tarifa,Boolean deliveryHabilitado,@Positive @Max(50) Integer capacidadParalela){}
 public record CompraEntrada(@NotNull Long proveedorId,@NotBlank @Size(max=255) String motivo,LocalDate fechaEsperada,
                            @NotEmpty @Size(max=100) List<@NotNull @Valid CompraItem> items,Long almacenId){}
 public record CompraItem(@NotNull Long insumoId,@NotNull @DecimalMin("0.001") @Digits(integer=9,fraction=3) BigDecimal cantidad,@NotNull @PositiveOrZero @Digits(integer=9,fraction=2) BigDecimal costoUnitario){}
 public record RecepcionEntrada(Long almacenId, @Size(max=100) List<@NotNull @Valid RecepcionItem> items,java.util.UUID solicitudId){}
 public record RecepcionItem(@NotNull Long detalleId,
                            @NotNull @PositiveOrZero @Digits(integer=9,fraction=3) BigDecimal aceptada,
                            @NotNull @PositiveOrZero @Digits(integer=9,fraction=3) BigDecimal rechazada,
                            @Size(max=255) String motivoRechazo,@Size(max=60) String lote,LocalDate vencimiento){}
 public record PagoEntrada(@NotNull Long medioId,@NotNull @Positive @Digits(integer=9,fraction=2) BigDecimal monto,String referencia,Long cajaId){}
 public record Motivo(@NotBlank @Size(max=255) String motivo){}
 public record RecetaEntrada(@NotNull Long productoId,@NotNull @DecimalMin("0.001") @Digits(integer=9,fraction=3) BigDecimal rendimiento,
                             @PositiveOrZero @Max(1440) int minutos,@Size(max=2000) String procedimiento,@Size(max=2000) String recursos,
                             @NotEmpty @Size(max=100) List<@NotNull @Valid Ingrediente> ingredientes,
                             @Size(max=150) String nombre,@PositiveOrZero @Max(1440) Integer minutosHorneado){}
 public record Ingrediente(@NotNull Long insumoId,@NotNull @DecimalMin("0.001") @Digits(integer=9,fraction=3) BigDecimal cantidad){}
 public record ProduccionEntrada(@NotNull Long recetaId,@Positive @Max(100_000) int cantidad,@NotNull LocalDate fecha,
                                 @Size(max=100) String responsable,@Size(max=255) String recurso,
                                 Long trabajadorId,Long almacenOrigenId,Long almacenDestinoId,Long equipoId){}
 public record ResultadoProduccion(@PositiveOrZero int conforme,@PositiveOrZero int defectuosa,@Size(max=2000) String observaciones){}
 public record EstadoProduccion(@NotNull OrdenProduccion.Estado estado,@Size(max=2000) String observaciones){}
 public record TributoEntrada(@NotNull @DecimalMin("0") @DecimalMax("100") @Digits(integer=3,fraction=4) BigDecimal porcentaje,boolean incluido,@NotNull LocalDateTime vigenteDesde,@NotBlank String motivo){}
 public record VentaEntrada(Long clienteId,@NotNull Long sucursalId,@NotEmpty @Size(max=100) List<@NotNull @Valid VentaItem> items,@NotNull @PositiveOrZero @Digits(integer=9,fraction=2) BigDecimal descuento,String motivoDescuento,@Valid PagoEntrada pago,Boolean credito,LocalDate vencimiento,@Size(max=40) String codigoCupon){
  public VentaEntrada(Long clienteId,Long sucursalId,List<VentaItem> items,BigDecimal descuento,String motivoDescuento,PagoEntrada pago){this(clienteId,sucursalId,items,descuento,motivoDescuento,pago,false,null,null);}
 }
 public record VentaItem(@NotNull Long productoId,@Positive int cantidad){}
 public record CajaEntrada(@NotNull Long sucursalId,@NotNull Long turnoId,@NotNull @PositiveOrZero @Digits(integer=9,fraction=2) BigDecimal fondoInicial){}
 public record MovimientoCajaEntrada(@NotNull MovimientoCaja.Tipo tipo,@NotNull @Positive @Digits(integer=9,fraction=2) BigDecimal monto,@NotBlank String motivo){}
 public record CierreCaja(@NotNull @PositiveOrZero @Digits(integer=9,fraction=2) BigDecimal saldoContado,String observacion){}
 public record StockEntrada(@NotNull @PositiveOrZero Integer stock,@NotBlank String motivo){}
 public record MermaEntrada(Long productoId,Long insumoId,@NotNull @DecimalMin("0.001") @Digits(integer=9,fraction=3) BigDecimal cantidad,@NotBlank String motivo,@NotBlank String destino){}
 public record SerieEntrada(@NotNull SerieComprobante.Tipo tipo,@NotBlank @Pattern(regexp="[A-Z0-9]{1,10}") String serie,@NotNull Long sucursalId){}
 public record ComprobanteEntrada(@NotNull Long ventaId,@NotNull Long serieId){}
 public record EmpresaEntrada(@NotBlank String razonSocial,@NotBlank String nombreComercial){}
 public record UsuarioEntrada(@NotBlank @Size(max=100) String username,@NotBlank String nombres,@NotBlank String apellidos,@NotNull Usuario.Rol rol,boolean activo,
  @Size(min=10,max=72) String password,@Size(min=10,max=72) String confirmacion){
  public UsuarioEntrada(String username,String nombres,String apellidos,Usuario.Rol rol,boolean activo){this(username,nombres,apellidos,rol,activo,null,null);}
 }
 public record ClaveEntrada(@NotBlank String actual,@Size(min=10,max=72) @NotBlank String nueva){}
}
