package com.panaderia.service;

import com.panaderia.domain.*;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class PoliticaService {
    private final OperacionSoporte s;
    public record Entrada(boolean fefo,boolean notificarPedidos,boolean acumularDescuentos,
                          @Min(0) @Max(2) int decimales,@NotNull RoundingMode redondeo,
                          @NotBlank String prioridadDescuentos) {}
    public PoliticaNegocio actual() { return s.listar(PoliticaNegocio.class).stream().findFirst().orElseGet(PoliticaNegocio::new); }
    public PoliticaNegocio consultar() { s.permiso(); return actual(); }
    @Transactional public PoliticaNegocio guardar(Entrada d) {
        s.iniciar();
        var prioridades=Arrays.asList(d.prioridadDescuentos().toUpperCase(Locale.ROOT).replace(" ","").split(","));
        if(prioridades.size()!=4 || !new HashSet<>(prioridades).equals(Set.of("PRODUCTO","PROMOCION","CUPON","GENERAL")))
            throw new IllegalArgumentException("Ordene PRODUCTO,PROMOCION,CUPON,GENERAL sin duplicados");
        if(!Set.of(RoundingMode.HALF_UP,RoundingMode.HALF_EVEN,RoundingMode.DOWN,RoundingMode.UP).contains(d.redondeo()))
            throw new IllegalArgumentException("Redondeo permitido: HALF_UP, HALF_EVEN, DOWN o UP");
        var p=actual();p.setFefo(d.fefo());p.setNotificarPedidos(d.notificarPedidos());p.setAcumularDescuentos(d.acumularDescuentos());
        p.setDecimales(d.decimales());p.setRedondeo(d.redondeo());p.setPrioridadDescuentos(String.join(",",prioridades));
        if(p.getId()==null)s.nuevo(p);
        s.auditar("CONFIGURACION","POLITICA_NEGOCIO",p.getId(),d.toString());return p;
    }
    public BigDecimal moneda(BigDecimal valor) { var p=actual();return valor.setScale(p.getDecimales(),p.getRedondeo()).setScale(2); }
}
