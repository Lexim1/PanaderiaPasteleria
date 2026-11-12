package com.panaderia.controller.api;

import com.panaderia.domain.OrdenProduccion;
import com.panaderia.domain.PlanProduccion;
import com.panaderia.service.PlanificacionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.List;

@RestController @RequiredArgsConstructor
@RequestMapping({"/api/gestion/planificacion", "/gestion/api/planificacion"})
public class PlanificacionApi {
    private final PlanificacionService planes;

    @GetMapping public List<PlanProduccion> listar() { return planes.listar(); }
    @GetMapping("/datos") public PlanificacionService.Datos datos() { return planes.datos(); }

    @GetMapping("/demanda")
    public PlanificacionService.Recomendacion demanda(@RequestParam LocalDate fecha, @RequestParam Long sucursalId,
                                                      @RequestParam(required=false) Long almacenId) {
        return planes.demanda(fecha, sucursalId, almacenId);
    }

    @PostMapping("/revisar")
    public PlanificacionService.Evaluacion revisar(@Valid @RequestBody PlanificacionService.Entrada datos,
                                                   @RequestParam(required=false) Long id) {
        return planes.revisar(datos, id);
    }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public PlanProduccion crear(@Valid @RequestBody PlanificacionService.Entrada datos) {
        return planes.guardar(null, datos);
    }
    @PutMapping("/{id}")
    public PlanProduccion editar(@PathVariable Long id, @Valid @RequestBody PlanificacionService.Entrada datos) {
        return planes.guardar(id, datos);
    }
    @PostMapping("/{id}/aprobar")
    public List<OrdenProduccion> aprobar(@PathVariable Long id) { return planes.aprobar(id); }
}
