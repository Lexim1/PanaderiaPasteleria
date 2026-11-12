package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.repository.AuditoriaGlobalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.List;

/** Escritura y consulta de la auditoría global (RF-PL-04). Solo inserta: no existe operación de edición ni borrado. */
@Service @RequiredArgsConstructor
public class AuditoriaGlobalService {
    private final AuditoriaGlobalRepository repo;

    @Transactional(propagation = Propagation.REQUIRED)
    public void registrar(String usuario, String categoria, String accion, Empresa empresa, String detalle) {
        var a = new AuditoriaGlobal();
        a.setUsuario(usuario);
        a.setCategoria(categoria);
        a.setAccion(accion);
        if (empresa != null) {
            a.setEmpresaId(empresa.getId());
            a.setEmpresaNombre(empresa.getRazonSocial());
        }
        a.setDetalle(detalle != null && detalle.length() > 2000 ? detalle.substring(0, 2000) : detalle);
        repo.save(a);
    }

    @Transactional(readOnly = true)
    public List<AuditoriaGlobal> consultar(Long empresaId, String categoria, String accion, LocalDate desde, LocalDate hasta, int limite) {
        if (desde != null && hasta != null && hasta.isBefore(desde)) throw new IllegalArgumentException("Rango de fechas inválido");
        var d = (desde == null ? LocalDate.of(2000, 1, 1) : desde).atStartOfDay();
        var h = (hasta == null ? LocalDate.of(2999, 12, 31) : hasta).plusDays(1).atStartOfDay();
        return repo.buscar(empresaId, blank(categoria), blank(accion), d, h, PageRequest.of(0, Math.max(1, Math.min(limite, 1000))));
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
