package com.panaderia.controller.api;

import com.panaderia.service.PuntoVentaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.math.BigDecimal;

@RestController
@RequestMapping({"/api/gestion/pos", "/gestion/api/pos"})
@RequiredArgsConstructor
public class PuntoVentaApi {
    private final PuntoVentaService pos;

    @GetMapping("/datos") public PuntoVentaService.Datos datos() { return pos.datos(); }
    @GetMapping("/stock")
    public Map<Long,BigDecimal> stock(@RequestParam Long sucursalId, @RequestParam(required=false) Long almacenId) {
        return pos.stock(sucursalId, almacenId);
    }
    @GetMapping("/ventas") public List<PuntoVentaService.VentaPos> historial() { return pos.historial(); }
    @GetMapping("/ventas/{id}") public PuntoVentaService.Ticket detalle(@PathVariable Long id) { return pos.ticket(id); }
    @PostMapping("/cotizar")
    public PuntoVentaService.Cotizacion cotizar(@Valid @RequestBody PuntoVentaService.SolicitudCotizacion datos) {
        return pos.cotizar(datos);
    }
    @PostMapping("/cobrar")
    public PuntoVentaService.Ticket cobrar(@Valid @RequestBody PuntoVentaService.Cobro datos) { return pos.cobrar(datos); }
}
