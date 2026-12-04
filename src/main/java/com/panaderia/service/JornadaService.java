package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.exception.NegocioException;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.*;

@Service @RequiredArgsConstructor @Transactional
public class JornadaService {
    private final OperacionSoporte s;
    public record Cierre(@NotNull Long sucursalId,@NotNull @PastOrPresent LocalDate fecha,@NotBlank @Size(max=1000) String observaciones) {}
    public void abierta(LocalDate fecha,Long sucursalId){if(fecha!=null&&sucursalId!=null&&s.listar(JornadaProduccion.class).stream().anyMatch(j->j.getFecha().equals(fecha)&&j.getSucursal().getId().equals(sucursalId)))throw new NegocioException("Jornada de producción cerrada; no se modifican sus resultados");}
    @Transactional(readOnly=true) public List<JornadaProduccion> listar(){s.permiso(PRODUCCION);return s.listar(JornadaProduccion.class);}
    public JornadaProduccion cerrar(Cierre d){
        s.iniciar(PRODUCCION);var suc=s.configuracion(d.sucursalId(),ConfiguracionOperativa.Tipo.SUCURSAL);abierta(d.fecha(),suc.getId());
        var ordenes=s.listar(OrdenProduccion.class).stream().filter(o->d.fecha().equals(o.getFecha())&&o.getSucursal()!=null&&o.getSucursal().getId().equals(suc.getId())).toList();
        if(ordenes.stream().anyMatch(o->o.getEstado()!=OrdenProduccion.Estado.FINALIZADA&&o.getEstado()!=OrdenProduccion.Estado.CANCELADA))throw new NegocioException("Finalice o cancele las órdenes pendientes antes de cerrar la jornada");
        var j=new JornadaProduccion();j.setSucursal(suc);j.setFecha(d.fecha());j.setOrdenes(ordenes.size());j.setProducidas(ordenes.stream().mapToInt(OrdenProduccion::getConforme).sum());j.setDefectuosas(ordenes.stream().mapToInt(OrdenProduccion::getDefectuosa).sum());
        j.setSobrantes(s.listar(Sobrante.class).stream().filter(x->x.getFecha().equals(d.fecha())&&x.getAlmacen()!=null&&x.getAlmacen().getSucursal().getId().equals(suc.getId())).mapToInt(Sobrante::getCantidad).sum());
        j.setMermas(s.listar(Merma.class).stream().filter(m->m.getCreado().toLocalDate().equals(d.fecha())&&m.getOrden()!=null&&m.getOrden().getSucursal()!=null&&m.getOrden().getSucursal().getId().equals(suc.getId())).map(Merma::getCantidad).reduce(BigDecimal.ZERO,BigDecimal::add));
        j.setObservaciones(d.observaciones());j.setUsuario(s.ctx.usuario().getUsername());s.nuevo(j);s.auditar("PRODUCCION","CERRAR_JORNADA",j.getId(),"Fecha="+d.fecha()+", producción="+j.getProducidas()+", sobrantes="+j.getSobrantes());return j;
    }
    @Transactional(readOnly=true) public Map<String,Object> resumen(LocalDate desde,LocalDate hasta){
        s.permiso(PRODUCCION);if(desde==null||hasta==null||hasta.isBefore(desde))throw new IllegalArgumentException("Rango de fechas inválido");
        var ordenes=s.listar(OrdenProduccion.class).stream().filter(o->!o.getFecha().isBefore(desde)&&!o.getFecha().isAfter(hasta)).toList();
        long retrasadas=ordenes.stream().filter(o->o.getEstado()!=OrdenProduccion.Estado.CANCELADA&&(o.getFinalizada()!=null?o.getFinalizada().toLocalDate().isAfter(o.getFecha()):o.getFecha().isBefore(LocalDate.now()))).count();
        return Map.of("ordenes",ordenes,"planificadas",ordenes.stream().mapToInt(OrdenProduccion::getCantidad).sum(),"producidas",ordenes.stream().mapToInt(OrdenProduccion::getConforme).sum(),"defectuosas",ordenes.stream().mapToInt(OrdenProduccion::getDefectuosa).sum(),"retrasadas",retrasadas,"canceladas",ordenes.stream().filter(o->o.getEstado()==OrdenProduccion.Estado.CANCELADA).count());
    }
}
