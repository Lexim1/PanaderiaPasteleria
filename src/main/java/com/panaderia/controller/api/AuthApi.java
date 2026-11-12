package com.panaderia.controller.api;

import com.panaderia.dto.PlataformaDto.*;
import com.panaderia.service.CuentaService;
import com.panaderia.service.EmpresaContexto;
import jakarta.validation.Valid;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController @RequestMapping("/api/auth")
public class AuthApi {
    private final EmpresaContexto c;
    private final CuentaService cuenta;

    public AuthApi(EmpresaContexto c, CuentaService cuenta) {
        this.c = c;
        this.cuenta = cuenta;
    }

    @Transactional(readOnly = true) @GetMapping("/me")
    public Map<String, Object> me() {
        var u = c.usuario();
        var r = new LinkedHashMap<String, Object>();
        r.put("username", u.getUsername());
        r.put("rol", u.getRol().name());
        r.put("empresa", u.getEmpresa() == null ? "Plataforma" : u.getEmpresa().getRazonSocial());
        return r;
    }

    /** Público (RF-AL-05): la respuesta no depende de si el correo existe. */
    @PostMapping("/recuperar")
    public Map<String, Object> recuperar(@Valid @RequestBody RecuperarEntrada d) {
        return cuenta.iniciarRecuperacion(d);
    }

    @PostMapping("/recuperar/confirmar")
    public Map<String, Object> confirmar(@Valid @RequestBody RecuperarConfirmar d) {
        return cuenta.confirmarRecuperacion(d);
    }
}
