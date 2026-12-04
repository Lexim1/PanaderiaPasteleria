package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.exception.NegocioException;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;
import static com.panaderia.domain.Usuario.Rol.*;

@Service @RequiredArgsConstructor @Transactional
public class SobrantesService {
    private final OperacionSoporte s;
    private final JornadaService jornadas;
    public record Entrada(@NotNull Long productoId,Long almacenId,@Positive int cantidad,@NotNull Sobrante.Destino destino,
                          @NotNull @PastOrPresent LocalDate fecha,@NotNull LocalDate limiteUso,@NotBlank @Size(max=255) String motivo) {}
    public record Reutilizar(@NotNull Long productoId,Long almacenId,@Positive int cantidadOrigen,@Positive int cantidadResultado,
                            @NotBlank @Size(max=255) String motivo,@Size(max=60) String lote,LocalDate vencimiento) {}
    @Transactional(readOnly=true) public List<Sobrante> listar(){s.permiso(PRODUCCION,ALMACEN);return s.listar(Sobrante.class);}
    @Transactional(readOnly=true) public List<Reaprovechamiento> transformaciones(){s.permiso(PRODUCCION,ALMACEN);return s.listar(Reaprovechamiento.class);}
    public Sobrante registrar(Entrada d){
        s.iniciar(PRODUCCION);var p=s.producto(d.productoId());if(!p.isActivo())throw new NegocioException("Producto inactivo");
        var almacen=s.existencias.almacen(d.almacenId(),null);jornadas.abierta(d.fecha(),almacen==null?null:almacen.getSucursal().getId());
        if(d.limiteUso().isBefore(d.fecha()))throw new IllegalArgumentException("El límite de uso no puede anteceder a la fecha del sobrante");
        if(d.destino()==Sobrante.Destino.VENTA_AUTORIZADA)s.permiso();
        var r=new Sobrante();r.setProducto(p);r.setAlmacen(almacen);r.setCantidad(d.cantidad());r.setDestino(d.destino());r.setFecha(d.fecha());r.setLimiteUso(d.limiteUso());r.setMotivo(d.motivo());r.setUsuario(s.ctx.usuario().getUsername());s.nuevo(r);
        s.stockProducto(p,almacen,-d.cantidad(),null,d.destino()==Sobrante.Destino.REAPROVECHAMIENTO||d.destino()==Sobrante.Destino.VENTA_AUTORIZADA?MovimientoExistencia.Tipo.RESERVA:MovimientoExistencia.Tipo.MERMA,"Sobrante #"+r.getId()+": "+d.motivo(),"SOBRANTE:"+r.getId());
        if(d.destino()==Sobrante.Destino.VENTA_AUTORIZADA)s.devolverProducto(p,d.cantidad(),"SOBRANTE:"+r.getId(),"Venta de sobrante autorizada: "+d.motivo());
        s.auditar("INVENTARIO","SOBRANTE",r.getId(),d.destino()+": "+d.cantidad());return r;
    }
    public Sobrante autorizarVenta(Long id,String motivo){
        s.iniciar();var r=s.bloquear(Sobrante.class,id);
        if(r.getDestino()!=Sobrante.Destino.REAPROVECHAMIENTO||r.getUtilizada()>0||r.getLimiteUso().isBefore(LocalDate.now()))throw new NegocioException("Solo se autoriza un sobrante reservado vigente sin utilizar");
        s.devolverProducto(s.producto(r.getProducto().getId()),r.getCantidad(),"SOBRANTE:"+id,"Venta autorizada de sobrante: "+motivo);r.setDestino(Sobrante.Destino.VENTA_AUTORIZADA);
        s.auditar("INVENTARIO","AUTORIZAR_SOBRANTE",id,motivo);return r;
    }
    public Reaprovechamiento transformar(Long id,Reutilizar d){
        s.iniciar(PRODUCCION);var r=s.bloquear(Sobrante.class,id);
        if(r.getDestino()!=Sobrante.Destino.REAPROVECHAMIENTO||r.getLimiteUso().isBefore(LocalDate.now()))throw new NegocioException("Sobrante no disponible o fuera del plazo de uso");
        if(d.cantidadOrigen()>r.getCantidad()-r.getUtilizada())throw new NegocioException("Cantidad superior al sobrante disponible");
        var producto=s.producto(d.productoId());if(!producto.isActivo()||producto.getId().equals(r.getProducto().getId()))throw new NegocioException("Seleccione un producto resultado activo distinto al origen");
        var almacen=s.existencias.almacen(d.almacenId(),null);jornadas.abierta(LocalDate.now(),almacen==null?null:almacen.getSucursal().getId());
        var t=new Reaprovechamiento();t.setSobrante(r);t.setProducto(producto);t.setAlmacen(almacen);t.setCantidadOrigen(d.cantidadOrigen());t.setCantidadResultado(d.cantidadResultado());t.setMotivo(d.motivo());t.setUsuario(s.ctx.usuario().getUsername());s.nuevo(t);
        var lote=producto.isControlaLote()?new ExistenciasService.DatosLote(d.lote(),d.vencimiento()):null;
        s.stockProducto(producto,almacen,d.cantidadResultado(),lote,MovimientoExistencia.Tipo.ENTRADA,"Reaprovechamiento #"+t.getId(),"REAPROVECHAMIENTO:"+t.getId());
        r.setUtilizada(r.getUtilizada()+d.cantidadOrigen());s.auditar("INVENTARIO","REAPROVECHAR",t.getId(),"Sobrante #"+id+", origen="+d.cantidadOrigen()+", resultado="+d.cantidadResultado());return t;
    }
}
