package com.panaderia.dto;

import com.panaderia.domain.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;

/** Entradas de la administración global (SUPERADMIN) y de la seguridad de cuenta (ADMIN / personal). */
public final class PlataformaDto {
    private PlataformaDto() {}

    private static final String USUARIO = "[A-Za-z0-9._@-]{4,100}";

    public record AdminEntrada(@NotBlank @Pattern(regexp = USUARIO, message = "Use 4 a 100 caracteres: letras, números, punto, guion, guion bajo o @") String username,
                               @NotBlank @Size(max = 100) String nombres,
                               @NotBlank @Size(max = 100) String apellidos,
                               @Email @Size(max = 150) String correo) {}

    /** estadoInicial admite PENDIENTE o ACTIVA; si se omite se usa app.empresa.estado-inicial. */
    public record EmpresaEntrada(@NotBlank @Pattern(regexp = "[0-9A-Za-z-]{6,20}", message = "RUC o identificador tributario: 6 a 20 caracteres alfanuméricos") String ruc,
                                 @NotBlank @Size(max = 150) String razonSocial,
                                 @Size(max = 150) String nombreComercial,
                                 EstadoEmpresa estadoInicial,
                                 @Valid AdminEntrada administrador) {}

    public record EmpresaEdicion(@NotBlank @Size(max = 150) String razonSocial, @Size(max = 150) String nombreComercial) {}

    public record CambioEstado(@NotNull EstadoEmpresa estado, @Size(max = 500) String motivo) {}

    public record ModulosEntrada(@NotNull @NotEmpty Map<Modulo, Boolean> modulos) {}

    public record ProcesarBaja(@NotNull EstadoEmpresa estadoFinal, @NotBlank @Size(max = 500) String motivo) {}

    public record Reactivacion(@NotBlank @Size(max = 500) String motivo, Boolean restablecerCredenciales) {}

    public record BajaEntrada(@NotBlank String password, boolean confirmar, @Size(max = 500) String motivo) {}

    public record CorreoEntrada(@NotBlank @Email @Size(max = 150) String correo) {}

    public record ClaveAdministradaEntrada(@Size(min = 10, max = 72) String nueva,
                                            @Size(min = 10, max = 72) String confirmacion) {}

    public record CodigoEntrada(@NotBlank @Pattern(regexp = "[0-9]{6}", message = "El código tiene 6 dígitos") String codigo) {}

    public record RecuperarEntrada(@NotBlank @Email @Size(max = 150) String correo) {}

    public record RecuperarConfirmar(@NotBlank @Email @Size(max = 150) String correo,
                                     @NotBlank @Pattern(regexp = "[0-9]{6}", message = "El código tiene 6 dígitos") String codigo,
                                     @NotBlank @Size(min = 10, max = 72) String nueva) {}
}
