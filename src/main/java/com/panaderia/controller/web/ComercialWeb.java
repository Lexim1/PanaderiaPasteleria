package com.panaderia.controller.web;
import com.panaderia.domain.*;
import com.panaderia.service.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import static com.panaderia.domain.Usuario.Rol.*;

@Controller @RequiredArgsConstructor
public class ComercialWeb {
    private final OperacionSoporte s;
    private final PanelService panel;
    @GetMapping({"/cuentas-cobrar","/gastos","/promociones","/devoluciones","/delivery","/sobrantes","/jornadas","/politicas","/conciliacion","/libro-mayor","/notificaciones-pedidos"})
    public String pagina(HttpServletRequest req,Model modelo){
        String clave=req.getRequestURI().substring(1);
        switch(clave){case "cuentas-cobrar","devoluciones","notificaciones-pedidos"->s.permiso(CAJERO);case "delivery"->s.permiso(CAJERO,REPARTIDOR);case "sobrantes","jornadas"->s.permiso(PRODUCCION);default->s.permiso();}
        modelo.addAttribute("navegacion",panel.navegacion());modelo.addAttribute("rutaActiva","/"+clave);modelo.addAttribute("modulo",clave);return "operaciones";
    }
}
