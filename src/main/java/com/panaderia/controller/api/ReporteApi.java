package com.panaderia.controller.api;
import com.panaderia.domain.*;import com.panaderia.service.OperacionSoporte;import lombok.RequiredArgsConstructor;import org.springframework.web.bind.annotation.*;import org.springframework.transaction.annotation.Transactional;import java.math.*;import java.time.*;import java.util.*;
@RestController @RequestMapping({"/api/gestion/reportes","/gestion/api/reportes"}) @RequiredArgsConstructor @Transactional(readOnly=true)
public class ReporteApi {
 private final OperacionSoporte s;
 @GetMapping("/ventas") public Map<String,Object> ventas(@RequestParam LocalDate desde,@RequestParam LocalDate hasta){
  s.permiso();if(hasta.isBefore(desde))throw new IllegalArgumentException("Rango inválido");var ventas=s.listar(Venta.class).stream().filter(v->v.getEstado()==Venta.Estado.CONFIRMADA&&!v.getCreado().toLocalDate().isBefore(desde)&&!v.getCreado().toLocalDate().isAfter(hasta)).toList();
  Map<String,BigDecimal> productos=new TreeMap<>(),categorias=new TreeMap<>(),usuarios=new TreeMap<>(),sucursales=new TreeMap<>(),medios=new TreeMap<>();
  for(var v:ventas){usuarios.merge(v.getUsuario(),v.getTotal(),BigDecimal::add);sucursales.merge(v.getSucursal().getNombre(),v.getTotal(),BigDecimal::add);for(var d:v.getDetalles()){productos.merge(d.getProducto().getCodigo()+" - "+d.getProducto().getNombre(),d.getSubtotal(),BigDecimal::add);categorias.merge(Objects.toString(d.getProducto().getCategoria(),"Sin categoría"),d.getSubtotal(),BigDecimal::add);}}
  var ids=ventas.stream().map(Venta::getId).toList();for(var p:s.listar(PagoOperacion.class))if(p.getVenta()!=null&&ids.contains(p.getVenta().getId()))medios.merge(p.getMedio().getNombre(),p.getMonto(),BigDecimal::add);
  return Map.of("desde",desde,"hasta",hasta,"porProductoSubtotal",productos,"porCategoriaSubtotal",categorias,"porUsuarioTotal",usuarios,"porSucursalTotal",sucursales,"porMedioPago",medios,"ventas",ventas);
 }
 @GetMapping("/inventario") public Map<String,Object> inventario(){s.permiso(Usuario.Rol.ALMACEN);return Map.of("productos",s.catalogoProductos(),"insumos",s.catalogoInsumos(),"movimientosProducto",s.listar(MovimientoProducto.class),"valorizacionInsumos",s.valorizacionInsumos());}
}
