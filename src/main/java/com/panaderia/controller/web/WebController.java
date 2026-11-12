package com.panaderia.controller.web;
import com.panaderia.service.*;import com.panaderia.dto.*;import com.panaderia.domain.*;import jakarta.validation.Valid;import org.springframework.stereotype.Controller;import org.springframework.ui.Model;import org.springframework.validation.BindingResult;import org.springframework.web.bind.annotation.*;import org.springframework.web.servlet.mvc.support.RedirectAttributes;
@Controller public class WebController {
 private final ProductoService productos;private final InsumoService insumos;private final PedidoService pedidos;private final EmpresaContexto contexto; private final PanelService panel;
 public WebController(ProductoService p,InsumoService i,PedidoService pe,EmpresaContexto c, PanelService panel){this.panel=panel;productos=p;insumos=i;pedidos=pe;contexto=c;}
 @ModelAttribute
 void navegacion(Model modelo, jakarta.servlet.http.HttpServletRequest request) {
   String ruta = request.getRequestURI();
   if (ruta.startsWith("/productos") || ruta.startsWith("/insumos") || ruta.startsWith("/pedidos")) {
     modelo.addAttribute("navegacion", panel.navegacion());
     modelo.addAttribute("rutaActiva", ruta.startsWith("/productos") ? "/catalogo" : ruta.startsWith("/insumos") ? "/insumos" : "/pedidos");
   }
 }
 @GetMapping("/login") String login(){return "login";} @GetMapping("/recuperar") String recuperar(){return "recuperar";}
 @GetMapping("/") String home(org.springframework.security.core.Authentication auth){boolean plataforma=auth!=null&&auth.getAuthorities().stream().anyMatch(a->a.getAuthority().equals("ROLE_SUPERADMIN"));return plataforma?"redirect:/superadmin":"redirect:/dashboard";}
 @GetMapping("/productos") String productos(Model m){m.addAttribute("productos",productos.listar());return "productos/lista";}
 @GetMapping("/productos/nuevo") String productoNuevo(Model m){m.addAttribute("form",new ProductoDto(null,"","","","",java.math.BigDecimal.ONE,0,true));return "productos/form";}
 @GetMapping("/productos/{id}/editar") String productoEditar(@PathVariable Long id,Model m){var p=productos.obtener(id);m.addAttribute("form",new ProductoDto(p.getId(),p.getCodigo(),p.getNombre(),p.getCategoria(),p.getUnidadVenta(),p.getPrecio(),p.getStock(),p.isActivo()));return "productos/form";}
 @PostMapping("/productos/guardar") String productoGuardar(@Valid @ModelAttribute("form") ProductoDto d,BindingResult br,RedirectAttributes ra){if(br.hasErrors())return "productos/form";productos.guardar(d,d.id());ra.addFlashAttribute("ok","Producto guardado");return "redirect:/productos";}
 @PostMapping("/productos/{id}/estado") String productoEstado(@PathVariable Long id,@RequestParam boolean activo,RedirectAttributes ra){productos.estado(id,activo);ra.addFlashAttribute("ok",activo?"Producto activado":"Producto desactivado");return "redirect:/productos";}
 @GetMapping("/insumos") String insumos(Model m){m.addAttribute("insumos",insumos.listar());return "insumos/lista";}
 @GetMapping("/insumos/nuevo") String insumoNuevo(Model m){m.addAttribute("form",new InsumoDto("","","unidad",java.math.BigDecimal.ZERO,java.math.BigDecimal.ZERO,true));return "insumos/form";}
 @GetMapping("/insumos/{id}/editar") String insumoEditar(@PathVariable Long id,Model m){var i=insumos.obtener(id);m.addAttribute("form",new InsumoDto(i.getCodigo(),i.getNombre(),i.getUnidadMedida(),i.getStockActual(),i.getStockMinimo(),i.isActivo()));m.addAttribute("id",id);return "insumos/form";}
 @PostMapping("/insumos/guardar") String insumoGuardar(@RequestParam(required=false) Long id,@Valid @ModelAttribute("form") InsumoDto d,BindingResult br,RedirectAttributes ra,Model m){if(br.hasErrors()){m.addAttribute("id",id);return "insumos/form";}insumos.guardar(d,id);ra.addFlashAttribute("ok","Insumo guardado");return "redirect:/insumos";}
 @GetMapping("/insumos/{id}/movimientos") String movimientos(@PathVariable Long id,Model m){m.addAttribute("insumo",insumos.obtener(id));m.addAttribute("movimientos",insumos.historial(id));m.addAttribute("form",new MovimientoDto(null,null,""));return "insumos/movimientos";}
 @PostMapping("/insumos/{id}/movimientos") String registrarMovimiento(@PathVariable Long id,@Valid @ModelAttribute("form") MovimientoDto d,BindingResult br,RedirectAttributes ra){if(br.hasErrors()){ra.addFlashAttribute("error","Revisa tipo, cantidad y motivo del movimiento");return "redirect:/insumos/"+id+"/movimientos";}insumos.movimiento(id,d);ra.addFlashAttribute("ok","Movimiento registrado");return "redirect:/insumos/"+id+"/movimientos";}
 @GetMapping("/pedidos") String listaPedidos(Model m){m.addAttribute("pedidos",pedidos.listar());return "pedidos/lista";}
 @GetMapping("/pedidos/nuevo") String pedidoNuevo(Model m){var f=new PedidoForm();f.setItems(java.util.List.of(new PedidoForm.Item()));m.addAttribute("form",f);m.addAttribute("productos",productos.listar().stream().filter(Producto::isActivo).map(ProductoRespuesta::desde).toList());m.addAttribute("modalidades",Pedido.Modalidad.values());return "pedidos/form";}
 @PostMapping("/pedidos") String pedidoCrear(@Valid @ModelAttribute("form") PedidoForm f,BindingResult br,Model m,RedirectAttributes ra){if(br.hasErrors()){m.addAttribute("productos",productos.listar().stream().filter(Producto::isActivo).map(ProductoRespuesta::desde).toList());m.addAttribute("modalidades",Pedido.Modalidad.values());return "pedidos/form";}try{var p=pedidos.crear(f.aDto());ra.addFlashAttribute("ok","Pedido creado");return "redirect:/pedidos/"+p.getId();}catch(RuntimeException e){m.addAttribute("error",e.getMessage());m.addAttribute("productos",productos.listar().stream().filter(Producto::isActivo).map(ProductoRespuesta::desde).toList());m.addAttribute("modalidades",Pedido.Modalidad.values());return "pedidos/form";}}
 @GetMapping("/pedidos/{id}") String detallePedido(@PathVariable Long id,Model m){m.addAttribute("pedido",pedidos.obtener(id));m.addAttribute("estados",Pedido.Estado.values());m.addAttribute("admin",contexto.admin());return "pedidos/detalle";}
 @PostMapping("/pedidos/{id}/estado") String estadoPedido(@PathVariable Long id,@RequestParam Pedido.Estado estado,RedirectAttributes ra){try{pedidos.cambiarEstado(id,estado);ra.addFlashAttribute("ok","Estado actualizado");}catch(RuntimeException e){ra.addFlashAttribute("error",e.getMessage());}return "redirect:/pedidos/"+id;}
}
