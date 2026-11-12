package com.panaderia.controller.web;

import com.panaderia.service.OperacionSoporte;
import com.panaderia.service.PanelService;
import com.panaderia.service.PuntoVentaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.NoSuchElementException;
import static com.panaderia.domain.Usuario.Rol.*;

@Controller @RequiredArgsConstructor
public class PanelWeb {
    private final PanelService panel;
    private final OperacionSoporte operacion;
    private final PuntoVentaService puntoVenta;

    @GetMapping("/dashboard")
    public String dashboard(Model modelo) {
        modelo.addAttribute("resumen", panel.resumen());
        return pagina(modelo, "dashboard", "/dashboard");
    }

    @GetMapping("/pos")
    public String pos(Model modelo) {
        operacion.permiso(CAJERO);
        return pagina(modelo, "pos", "/pos");
    }

    @GetMapping("/pos/ticket/{id}")
    public String ticket(@PathVariable Long id, Model modelo) {
        try {
            modelo.addAttribute("ticket", puntoVenta.ticket(id));
            return "ticket";
        } catch (NoSuchElementException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Venta no encontrada");
        }
    }

    @GetMapping("/catalogo")
    public String catalogo(Model modelo) {
        operacion.permiso(CAJERO, PANADERO, PRODUCCION, ALMACEN, COMPRADOR);
        return pagina(modelo, "catalogo", "/catalogo");
    }

    @GetMapping("/taller")
    public String taller(Model modelo) {
        operacion.permiso(PANADERO, PRODUCCION);
        return pagina(modelo, "taller", "/taller");
    }

    @GetMapping("/inventario")
    public String inventario(Model modelo) {
        operacion.permiso(ALMACEN, COMPRADOR);
        return pagina(modelo, "inventario", "/inventario");
    }

    private String pagina(Model modelo, String vista, String ruta) {
        modelo.addAttribute("navegacion", panel.navegacion());
        modelo.addAttribute("rutaActiva", ruta);
        return vista;
    }
}
