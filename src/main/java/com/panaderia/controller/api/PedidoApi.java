package com.panaderia.controller.api;

import com.panaderia.domain.Pedido;
import com.panaderia.dto.*;
import com.panaderia.service.PedidoService;
import jakarta.validation.Valid;
import org.springframework.data.domain.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/pedidos")
@Tag(name="Pedidos")
public class PedidoApi {
    private final PedidoService s;

    public PedidoApi(PedidoService s) { this.s = s; }

    @GetMapping
    public PaginaRespuesta<PedidoResumenRespuesta> listar(@RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size, @RequestParam(required=false) Pedido.Estado estado,
            @RequestParam(required=false) LocalDate desde, @RequestParam(required=false) LocalDate hasta) {
        if (page < 0 || size < 1 || size > 100) throw new IllegalArgumentException("page debe ser >= 0 y size entre 1 y 100");
        Page<PedidoResumenRespuesta> p = s.buscar(estado, desde, hasta,
                PageRequest.of(page, size, Sort.by("fechaCreacion").descending()));
        return new PaginaRespuesta<>(p.getContent(),p.getNumber(),p.getSize(),p.getTotalElements(),p.getTotalPages());
    }

    @GetMapping("/{id}")
    public PedidoRespuesta uno(@PathVariable Long id) { return s.detalle(id); }

    @PostMapping
    public ResponseEntity<PedidoRespuesta> crear(@Valid @RequestBody PedidoDto d) {
        var p = s.crearRespuesta(d);
        return ResponseEntity.created(URI.create("/api/pedidos/" + p.id())).body(p);
    }

    @PutMapping("/{id}")
    public PedidoRespuesta editar(@PathVariable Long id, @Valid @RequestBody PedidoDto datos) {
        return s.editar(id, datos);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) { s.eliminar(id); }

    @PatchMapping("/{id}/estado")
    public PedidoRespuesta estado(@PathVariable Long id, @Valid @RequestBody EstadoPedidoEntrada d) {
        return s.cambiarEstadoRespuesta(id,d.estado());
    }
}
