package com.panaderia.controller.web;
import com.panaderia.service.EmpresaContexto;
import com.panaderia.service.PanelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
@Controller @RequiredArgsConstructor
public class GestionWeb {
 private final EmpresaContexto ctx;
 private final PanelService panel;
 @GetMapping("/gestion") public String gestion(@RequestParam(required=false) String modulo, Model model){
  model.addAttribute("rol",ctx.usuario().getRol().name());
  model.addAttribute("navegacion",panel.navegacion());
  model.addAttribute("rutaActiva",modulo==null?"/gestion":"/gestion?modulo="+modulo);
  return "gestion";
 }
 @GetMapping("/cambiar-clave") public String clave(Model model){model.addAttribute("claveAdministrada",ctx.usuario().claveAdministrada());return "clave";}
}
