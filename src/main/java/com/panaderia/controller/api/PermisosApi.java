package com.panaderia.controller.api;

import com.panaderia.service.PermisosService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequiredArgsConstructor
@RequestMapping({"/api/gestion/usuarios/{id}/permisos", "/gestion/api/usuarios/{id}/permisos"})
public class PermisosApi {
    private final PermisosService permisos;

    @GetMapping public List<PermisosService.Regla> listar(@PathVariable Long id) { return permisos.listar(id); }

    @PutMapping public List<PermisosService.Regla> editar(@PathVariable Long id, @Valid @RequestBody PermisosService.Entrada datos) {
        return permisos.actualizar(id, datos);
    }
}
