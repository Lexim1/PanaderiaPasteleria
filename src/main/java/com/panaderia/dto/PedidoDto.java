package com.panaderia.dto;

import com.panaderia.domain.Pedido;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;
import java.util.List;

public record PedidoDto(
        @NotBlank(message="El nombre del cliente es obligatorio") @Size(max=255) String nombreCliente,
        @Size(max=255) String contacto,
        @NotNull(message="La modalidad es obligatoria") Pedido.Modalidad modalidad,
        @Size(max=255) String direccionEntrega,
        @NotEmpty(message="Debe incluir al menos un producto") @Size(max=100) List<@NotNull @Valid Item> items,
        LocalDateTime fechaEntrega, @Size(max=2000) String personalizacion,
        Boolean reservarStock, Long sucursalId, Long almacenId) {
    public PedidoDto(String nombre, String contacto, Pedido.Modalidad modalidad, String direccion, List<Item> items) {
        this(nombre, contacto, modalidad, direccion, items, null, null, null, null, null);
    }
    public PedidoDto(String nombre, String contacto, Pedido.Modalidad modalidad, String direccion, List<Item> items,
                     LocalDateTime entrega, String personalizacion) {
        this(nombre, contacto, modalidad, direccion, items, entrega, personalizacion, null, null, null);
    }
    public record Item(@NotNull(message="El producto es obligatorio") Long productoId,
                       @Positive(message="La cantidad debe ser mayor que cero") @Max(1_000_000) int cantidad) {}
}
