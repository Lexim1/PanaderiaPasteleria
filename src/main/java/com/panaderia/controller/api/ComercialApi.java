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

@RestController @RequiredArgsConstructor
@RequestMapping({"/api/gestion","/gestion/api"})
@Transactional
public class ComercialApi {
    private final OperacionSoporte s;
    private final FinanzasService finanzas;
    private final PoliticaService politicas;
    private final PromocionesService promociones;
    @GetMapping("/politicas") public PoliticaNegocio politicas(){return politicas.consultar();}
    @PutMapping("/politicas") public PoliticaNegocio politica(@Valid @RequestBody PoliticaService.Entrada d){return politicas.guardar(d);}
    @GetMapping({"/promociones","/cupones"}) public List<Promocion> promociones(){return promociones.listar();}
    @GetMapping("/promociones/{id}") public Promocion promocion(@PathVariable Long id){s.permiso();return s.obtener(Promocion.class,id);}
    @PostMapping("/promociones") @ResponseStatus(HttpStatus.CREATED) public Promocion promocion(@Valid @RequestBody PromocionesService.Entrada d){return promociones.guardar(null,d);}
    @PutMapping("/promociones/{id}") public Promocion promocion(@PathVariable Long id,@Valid @RequestBody PromocionesService.Entrada d){return promociones.guardar(id,d);}
    @DeleteMapping("/promociones/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void borrarPromocion(@PathVariable Long id){promociones.desactivar(id);}
    @GetMapping("/cuentas-cobrar") public List<FinanzasService.Cuenta> cuentas(){return finanzas.cuentas();}
    @PostMapping("/ventas/{id}/abonos") @ResponseStatus(HttpStatus.CREATED) public PagoOperacion abono(@PathVariable Long id,@Valid @RequestBody PagoEntrada d){return finanzas.abonar(id,d);}
    @GetMapping("/gastos") public List<Gasto> gastos(){return finanzas.gastos();}
    @GetMapping("/gastos/{id}") public Gasto gasto(@PathVariable Long id){s.permiso();return s.obtener(Gasto.class,id);}
    @PostMapping("/gastos") @ResponseStatus(HttpStatus.CREATED) public Gasto gasto(@Valid @RequestBody FinanzasService.GastoEntrada d){return finanzas.registrarGasto(d);}
    @PutMapping("/gastos/{id}") public Gasto gasto(@PathVariable Long id,@Valid @RequestBody FinanzasService.CorreccionGasto d){return finanzas.editarGasto(id,d);}
    @DeleteMapping("/gastos/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void anularGasto(@PathVariable Long id,@Valid @RequestBody Motivo d){finanzas.anularGasto(id,d);}
    @GetMapping("/conciliacion") public List<Map<String,Object>> conciliacion(){return finanzas.digitales();}
    @PutMapping("/conciliacion/{id}") public PagoOperacion conciliar(@PathVariable Long id,@Valid @RequestBody FinanzasService.Conciliacion d){return finanzas.conciliar(id,d);}
    @GetMapping("/devoluciones") public List<DevolucionVenta> devoluciones(){return finanzas.devoluciones();}
    @GetMapping("/devoluciones/{id}") public DevolucionVenta devolucion(@PathVariable Long id){s.permiso(CAJERO);return s.obtener(DevolucionVenta.class,id);}
    @PostMapping("/ventas/{id}/devoluciones") @ResponseStatus(HttpStatus.CREATED) public DevolucionVenta devolver(@PathVariable Long id,@Valid @RequestBody FinanzasService.Devolver d){return finanzas.devolver(id,d);}
    @GetMapping("/notas-credito") public List<NotaCredito> notas(){return finanzas.notas();}
    @GetMapping("/notas-credito/{id}") public NotaCredito nota(@PathVariable Long id){s.permiso(CAJERO);return s.obtener(NotaCredito.class,id);}
    @GetMapping("/libro-mayor") public Map<String,Object> libro(@RequestParam LocalDate desde,@RequestParam LocalDate hasta){return finanzas.libro(desde,hasta);}
}
