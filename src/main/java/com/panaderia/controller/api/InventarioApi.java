package com.panaderia.controller.api;

import com.panaderia.service.InventarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequiredArgsConstructor
@RequestMapping({"/api/gestion/inventario", "/gestion/api/inventario"})
public class InventarioApi {
    private final InventarioService inventario;

    @GetMapping public InventarioService.Vista consultar() { return inventario.consultar(); }

    @GetMapping("/movimientos")
    public List<InventarioService.Movimiento> movimientos(@RequestParam(required=false) Long almacenId) {
        return inventario.historial(almacenId);
    }

    @PostMapping("/ajustes") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ajustar(@Valid @RequestBody InventarioService.Ajuste datos) { inventario.ajustar(datos); }

    @PostMapping("/traslados") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void transferir(@Valid @RequestBody InventarioService.Traslado datos) { inventario.transferir(datos); }

    @PutMapping("/control-lote") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void controlLote(@Valid @RequestBody InventarioService.ControlLote datos) { inventario.controlLote(datos); }
}
