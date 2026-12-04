package com.panaderia.controller.api;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panaderia.domain.Auditoria;
import com.panaderia.service.OperacionSoporte;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequiredArgsConstructor @Transactional(readOnly=true)
@RequestMapping({"/api/gestion/auditoria","/gestion/api/auditoria"})
public class AuditoriaCambiosApi {
    private final OperacionSoporte s;
    private final ObjectMapper json;
    public record Cambio(String campo,String anterior,String actual){}
    @GetMapping("/{id}/cambios") public List<Cambio> cambios(@PathVariable Long id)throws Exception{
        s.permiso();var a=s.obtener(Auditoria.class,id);var antes=json.readTree(Objects.requireNonNullElse(a.getEstadoAnterior(),"{}"));var despues=json.readTree(Objects.requireNonNullElse(a.getEstadoActual(),"{}"));
        var claves=new LinkedHashSet<String>();antes.fieldNames().forEachRemaining(claves::add);despues.fieldNames().forEachRemaining(claves::add);
        return claves.stream().map(k->new Cambio(k,antes.path(k).isMissingNode()||antes.path(k).isNull()?"—":antes.path(k).asText(),despues.path(k).isMissingNode()||despues.path(k).isNull()?"—":despues.path(k).asText())).toList();
    }
}
