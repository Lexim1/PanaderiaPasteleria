package com.panaderia.controller.api;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.ClaveEntrada;
import com.panaderia.dto.PlataformaDto.*;
import com.panaderia.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;

/**
 * Administración global. Se expone en /api/superadmin (Postman, HTTP Basic) y en /superadmin/api (panel, sesión + CSRF).
 * Ambos accesos exigen el rol SUPERADMIN en la configuración de seguridad y de nuevo en el servicio.
 */
@RestController @RequestMapping({"/api/superadmin", "/superadmin/api"}) @RequiredArgsConstructor
public class SuperAdminApi {
    private final PlataformaService plataforma;
    private final RespaldoService respaldos;
    private final RestauracionService restauraciones;
    @GetMapping("/restauraciones") public List<RestauracionSistema> restauraciones(){return restauraciones.listar();}
    @PostMapping("/respaldos/{id}/preparar-restauracion") public Map<String,Object> prepararRestauracion(@PathVariable Long id){return restauraciones.preparar(id);}
    @PostMapping("/respaldos/{id}/restaurar") public RestauracionSistema restaurar(@PathVariable Long id,@Valid @RequestBody RestauracionService.Confirmacion d){return restauraciones.restaurar(id,d);}

    @GetMapping("/empresas")
    public List<Map<String, Object>> empresas(@RequestParam(required = false) EstadoEmpresa estado, @RequestParam(required = false) String q) {
        return plataforma.listar(estado, q);
    }

    @PostMapping("/empresas") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> crearEmpresa(@Valid @RequestBody EmpresaEntrada d) {
        return plataforma.crearEmpresa(d);
    }

    @GetMapping("/empresas/{id}")
    public Map<String, Object> empresa(@PathVariable Long id) {
        return plataforma.detalle(id);
    }

    @PutMapping("/empresas/{id}")
    public Map<String, Object> editar(@PathVariable Long id, @Valid @RequestBody EmpresaEdicion d) {
        return plataforma.editarEmpresa(id, d);
    }

    @PostMapping("/empresas/{id}/estado")
    public Map<String, Object> estado(@PathVariable Long id, @Valid @RequestBody CambioEstado d) {
        return plataforma.cambiarEstado(id, d);
    }

    @DeleteMapping("/empresas/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactivar(@PathVariable Long id) {
        plataforma.cambiarEstado(id, new CambioEstado(EstadoEmpresa.DESACTIVADA, "Baja de empresa por API"));
    }

    @GetMapping("/empresas/{id}/modulos")
    public List<Map<String, Object>> modulos(@PathVariable Long id) {
        return plataforma.modulos(id);
    }

    @PutMapping("/empresas/{id}/modulos")
    public List<Map<String, Object>> actualizarModulos(@PathVariable Long id, @Valid @RequestBody ModulosEntrada d) {
        return plataforma.actualizarModulos(id, d);
    }

    @PostMapping("/empresas/{id}/administrador") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> administrador(@PathVariable Long id, @Valid @RequestBody AdminEntrada d) {
        return plataforma.crearAdministrador(id, d);
    }

    @PostMapping("/empresas/{id}/usuarios/{usuarioId}/restablecer-clave")
    public Map<String, Object> restablecerClave(@PathVariable Long id, @PathVariable Long usuarioId) {
        return plataforma.restablecerClaveUsuario(id, usuarioId);
    }

    @PostMapping("/usuarios/{id}/desbloquear")
    public Map<String, Object> desbloquear(@PathVariable Long id) {
        return plataforma.desbloquearUsuario(id);
    }

    @GetMapping("/bajas")
    public List<Map<String, Object>> bajas(@RequestParam(required = false) SolicitudBaja.Estado estado) {
        return plataforma.solicitudesBaja(estado);
    }

    @PostMapping("/empresas/{id}/baja/procesar")
    public Map<String, Object> procesarBaja(@PathVariable Long id, @Valid @RequestBody ProcesarBaja d) {
        return plataforma.procesarBaja(id, d);
    }

    @PostMapping("/empresas/{id}/reactivar")
    public Map<String, Object> reactivar(@PathVariable Long id, @Valid @RequestBody Reactivacion d) {
        return plataforma.reactivar(id, d);
    }

    @GetMapping("/auditoria")
    public List<AuditoriaGlobal> auditoria(@RequestParam(required = false) Long empresaId, @RequestParam(required = false) String categoria,
                                           @RequestParam(required = false) String accion, @RequestParam(required = false) LocalDate desde,
                                           @RequestParam(required = false) LocalDate hasta, @RequestParam(defaultValue = "200") int limite) {
        return plataforma.consultarAuditoria(empresaId, categoria, accion, desde, hasta, limite);
    }

    @PostMapping("/clave") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clave(@Valid @RequestBody ClaveEntrada d) {
        plataforma.cambiarClave(d);
    }

    // ---------- Respaldos (RF-AU-02, RF-AU-03) ----------

    @PostMapping("/respaldos") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> generarRespaldo() {
        return respaldos.generarManual();
    }

    @GetMapping("/respaldos")
    public List<Map<String, Object>> respaldos() {
        return respaldos.listar();
    }

    @PostMapping("/respaldos/{id}/verificar")
    public Map<String, Object> verificarRespaldo(@PathVariable Long id) {
        return respaldos.verificar(id);
    }
}
