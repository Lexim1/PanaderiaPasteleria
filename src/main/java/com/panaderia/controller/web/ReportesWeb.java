package com.panaderia.controller.web;

import com.panaderia.service.EmpresaContexto;
import com.panaderia.service.ExportacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;

@Controller @RequiredArgsConstructor
public class ReportesWeb {
    private static final Map<String, String> NOMBRES = Map.of("produccion", "producción");
    private final ExportacionService exportacion;
    private final EmpresaContexto contexto;

    @GetMapping("/reportes/exportacion")
    public String reporte(@RequestParam(defaultValue="ventas") String tipo,
                          @RequestParam(required=false) LocalDate desde,
                          @RequestParam(required=false) LocalDate hasta, Model modelo) {
        var datos = exportacion.exportar(tipo, desde, hasta);
        modelo.addAttribute("reporte", datos);
        modelo.addAttribute("nombre", NOMBRES.getOrDefault(datos.tipo(), datos.tipo()));
        modelo.addAttribute("tipos", ExportacionService.TIPOS.stream()
                .map(valor -> Map.entry(valor, NOMBRES.getOrDefault(valor, valor))).toList());
        modelo.addAttribute("encabezados", datos.columnas().stream()
                .map(ReportesWeb::encabezado).toList());
        modelo.addAttribute("filas", datos.filas().stream()
                .map(fila -> datos.columnas().stream().map(c -> fila.get(c)).toList()).toList());
        modelo.addAttribute("empresa", contexto.usuario().getEmpresa().getRazonSocial());
        modelo.addAttribute("desde", desde);
        modelo.addAttribute("hasta", hasta);
        return "reporte-imprimible";
    }

    private static String encabezado(String columna) {
        if ("id".equals(columna)) return "ID";
        String texto = columna.replaceAll("([a-z])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT);
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
