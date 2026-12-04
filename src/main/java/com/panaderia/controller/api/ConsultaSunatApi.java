package com.panaderia.controller.api;
import com.panaderia.service.ConsultaSunatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
@RestController @RequiredArgsConstructor
@RequestMapping({"/api/gestion","/gestion/api"})
public class ConsultaSunatApi {
    private final ConsultaSunatService sunat;
    @GetMapping("/consulta-documento/{numero}") public ConsultaSunatService.Documento consultar(@PathVariable String numero){return sunat.documento(numero);}
    @GetMapping("/tipo-cambio") public ConsultaSunatService.TipoCambio cambio(){return sunat.tipoCambio();}
}
