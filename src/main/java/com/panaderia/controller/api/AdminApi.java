package com.panaderia.controller.api;

import com.panaderia.domain.AccesoUsuario;
import com.panaderia.dto.PlataformaDto.*;
import com.panaderia.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

/**
 * Funciones de cuenta y de administración de la empresa: correo de recuperación, módulos habilitados, asistente de
 * configuración, baja del servicio, exportación de datos e historial de accesos.
 */
@RestController @RequestMapping({"/api/gestion", "/gestion/api"}) @RequiredArgsConstructor
public class AdminApi {
    private final CuentaService cuenta;
    private final ModulosService modulos;
    private final ExportacionService exportacion;
    private final AsistenteConfiguracionService asistente;
    private final AccesoService accesos;
    private final EmpresaContexto ctx;
    private final OperacionSoporte s;
    private final PermisosService permisos;

    @GetMapping("/cuenta")
    public Map<String, Object> cuenta() {
        return cuenta.estadoCuenta();
    }

    @PostMapping("/correo-recuperacion")
    public Map<String, Object> solicitarCorreo(@Valid @RequestBody CorreoEntrada d) {
        return cuenta.solicitarVerificacionCorreo(d);
    }

    @PostMapping("/correo-recuperacion/verificar")
    public Map<String, Object> verificarCorreo(@Valid @RequestBody CodigoEntrada d) {
        return cuenta.verificarCorreo(d);
    }

    @GetMapping("/modulos")
    public List<Map<String, Object>> modulos() {
        var usuario = ctx.usuario();
        return modulos.listar(ctx.empresaId()).stream().map(r -> {
            var modulo = (com.panaderia.domain.Modulo)r.get("modulo");
            var copia = new LinkedHashMap<String,Object>(r);
            boolean visible = Boolean.TRUE.equals(r.get("habilitado")) && permisos.permite(usuario, modulo, false);
            copia.put("habilitado", visible);
            copia.put("operable", visible && permisos.permite(usuario, modulo, true));
            return (Map<String,Object>)copia;
        }).toList();
    }

    @GetMapping("/asistente")
    public Map<String, Object> asistente() {
        return asistente.pendientes();
    }

    @GetMapping("/baja")
    public Map<String, Object> estadoBaja() {
        return cuenta.estadoBaja();
    }

    @PostMapping("/baja") @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> solicitarBaja(@Valid @RequestBody BajaEntrada d) {
        return cuenta.solicitarBaja(d);
    }

    @DeleteMapping("/baja")
    public Map<String, Object> retirarBaja() {
        return cuenta.retirarSolicitudBaja();
    }

    @GetMapping("/exportacion")
    public ResponseEntity<?> exportar(@RequestParam String tipo, @RequestParam(defaultValue = "json") String formato,
                                      @RequestParam(required = false) LocalDate desde, @RequestParam(required = false) LocalDate hasta) {
        var r = exportacion.exportar(tipo, desde, hasta);
        if ("csv".equalsIgnoreCase(formato)) {
            byte[] cuerpo = ExportacionService.aCsv(r).getBytes(StandardCharsets.UTF_8);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + r.tipo() + "-" + LocalDate.now() + ".csv\"")
                    .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8)).body(cuerpo);
        }
        if (!"json".equalsIgnoreCase(formato)) throw new IllegalArgumentException("Formato no disponible. Valores permitidos: json, csv");
        var m = new LinkedHashMap<String, Object>();
        m.put("tipo", r.tipo());
        m.put("registros", r.filas().size());
        m.put("columnas", r.columnas());
        m.put("datos", r.filas());
        return ResponseEntity.ok(m);
    }

    @GetMapping("/exportacion/tipos")
    public List<String> tiposExportacion() {
        s.permiso();
        return ExportacionService.TIPOS;
    }

    @GetMapping("/accesos")
    public List<AccesoUsuario> accesos(@RequestParam(required = false) String usuario, @RequestParam(required = false) AccesoUsuario.Evento evento,
                                       @RequestParam(required = false) LocalDate desde, @RequestParam(required = false) LocalDate hasta,
                                       @RequestParam(defaultValue = "200") int limite) {
        s.permiso();
        return accesos.consultar(ctx.empresaId(), usuario, evento, desde, hasta, limite);
    }

    @PostMapping("/usuarios/{id}/restablecer-clave")
    public Map<String, Object> restablecerClave(@PathVariable Long id, @Valid @RequestBody(required = false) ClaveAdministradaEntrada d) {
        return cuenta.restablecerClave(id, d);
    }

    @PostMapping("/usuarios/{id}/desbloquear")
    public Map<String, Object> desbloquear(@PathVariable Long id) {
        return cuenta.desbloquear(id);
    }
}
