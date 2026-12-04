package com.panaderia.controller.api;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.*;

@RestController @RequiredArgsConstructor @Transactional
@RequestMapping({"/api/gestion","/gestion/api"})
public class OperacionAvanzadaApi {
    private final OperacionSoporte s;
    private final EmpresaContexto ctx;
    private final SobrantesService sobrantes;
    private final JornadaService jornadas;
    private final EntregaService entregas;
    private final OperacionesPedidoService pedidos;
    private final NotificacionesPedidoService notificaciones;
    @GetMapping("/sobrantes") public List<Sobrante> sobrantes(){return sobrantes.listar();}
    @PostMapping("/sobrantes") @ResponseStatus(HttpStatus.CREATED) public Sobrante sobrante(@Valid @RequestBody SobrantesService.Entrada d){return sobrantes.registrar(d);}
    @PostMapping("/sobrantes/{id}/autorizar-venta") public Sobrante autorizar(@PathVariable Long id,@Valid @RequestBody Motivo d){return sobrantes.autorizarVenta(id,d.motivo());}
    @PostMapping("/sobrantes/{id}/reaprovechar") @ResponseStatus(HttpStatus.CREATED) public Reaprovechamiento reaprovechar(@PathVariable Long id,@Valid @RequestBody SobrantesService.Reutilizar d){return sobrantes.transformar(id,d);}
    @GetMapping("/sobrantes/reaprovechamientos") public List<Reaprovechamiento> reaprovechamientos(){return sobrantes.transformaciones();}
    @GetMapping("/jornadas") public List<JornadaProduccion> jornadas(){return jornadas.listar();}
    @PostMapping("/jornadas") @ResponseStatus(HttpStatus.CREATED) public JornadaProduccion cerrar(@Valid @RequestBody JornadaService.Cierre d){return jornadas.cerrar(d);}
    @GetMapping("/jornadas/produccion") public Map<String,Object> produccion(@RequestParam LocalDate desde,@RequestParam LocalDate hasta){return jornadas.resumen(desde,hasta);}
    @GetMapping("/delivery") public List<EntregaService.Ficha> entregas(){return entregas.listar();}
    @GetMapping("/delivery/opciones") public Map<String,Object> opciones(){return entregas.opciones();}
    @PostMapping("/delivery") @ResponseStatus(HttpStatus.CREATED) public EntregaService.Ficha asignar(@Valid @RequestBody EntregaService.Asignar d){return entregas.asignar(null,d);}
    @PutMapping("/delivery/{id}") public EntregaService.Ficha reasignar(@PathVariable Long id,@Valid @RequestBody EntregaService.Asignar d){return entregas.asignar(id,d);}
    @PostMapping("/delivery/{id}/resultado") public EntregaService.Ficha resultado(@PathVariable Long id,@Valid @RequestBody EntregaService.Confirmar d){return entregas.confirmar(id,d);}
    @DeleteMapping("/delivery/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void cancelarEntrega(@PathVariable Long id,@Valid @RequestBody Motivo d){entregas.cancelar(id,d.motivo());}
    @PostMapping("/pedidos/{id}/reembolsos") @ResponseStatus(HttpStatus.CREATED) public AnticipoPedido reembolsar(@PathVariable Long id,@Valid @RequestBody OperacionesPedidoService.Reembolso d){return pedidos.reembolsar(id,d);}
    @PostMapping("/pedidos/{id}/cobrar") @ResponseStatus(HttpStatus.CREATED) public Venta cobrar(@PathVariable Long id,@Valid @RequestBody OperacionesPedidoService.CobroPedido d){return pedidos.cobrar(id,d);}
    @GetMapping("/notificaciones-pedidos") public List<NotificacionesPedidoService.Aviso> notificaciones(){return notificaciones.listar();}
    @PutMapping("/notificaciones-pedidos/{id}/leida") @ResponseStatus(HttpStatus.NO_CONTENT) public void leida(@PathVariable Long id){notificaciones.leida(id);}
    @GetMapping("/operacion-datos") public Map<String,Object> datos(){
        s.permiso(CAJERO,PRODUCCION,PANADERO,ALMACEN);
        var productos=s.catalogoProductos().stream().filter(com.panaderia.dto.ProductoRespuesta::activo).map(p->Map.of("id",(Object)p.id(),"nombre",p.codigo()+" · "+p.nombre())).toList();
        var config=s.listar(ConfiguracionOperativa.class).stream().filter(RegistroEmpresa::isActivo).toList();
        return Map.of("productos",productos,"configuracion",config,"esAdmin",ctx.admin());
    }
}
