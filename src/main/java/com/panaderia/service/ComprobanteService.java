package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.exception.NegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.panaderia.domain.Usuario.Rol.*;

/** Registro interno de comprobantes. No comunica ni acredita aceptación por SUNAT. */
@Service @RequiredArgsConstructor @Transactional
public class ComprobanteService {
    private final OperacionSoporte s;
    public SerieComprobante serie(SerieEntrada d){s.iniciar();var suc=s.configuracion(d.sucursalId(),ConfiguracionOperativa.Tipo.SUCURSAL);if(s.listar(SerieComprobante.class).stream().anyMatch(x->x.getTipo()==d.tipo()&&x.getSerie().equals(d.serie())&&x.getSucursal().getId().equals(suc.getId())))throw new NegocioException("Serie duplicada");var r=new SerieComprobante();r.setTipo(d.tipo());r.setSerie(d.serie());r.setSucursal(suc);s.nuevo(r);s.auditar("COMPROBANTES","CREAR_SERIE",r.getId(),d.serie());return r;}
    public Comprobante emitir(ComprobanteEntrada d){
        s.iniciar(CAJERO);var v=s.bloquear(Venta.class,d.ventaId());if(v.getEstado()!=Venta.Estado.CONFIRMADA)throw new NegocioException("Venta anulada");
        if(s.listar(Comprobante.class).stream().anyMatch(x->x.getVenta().getId().equals(v.getId())))throw new NegocioException("La venta ya tiene comprobante; no se renumera");
        var serie=s.bloquear(SerieComprobante.class,d.serieId());s.activo(serie);if(!serie.getSucursal().getId().equals(v.getSucursal().getId()))throw new NegocioException("Serie de otra sucursal");
        if(v.getCliente()==null||v.getCliente().getDocumento()==null||v.getCliente().getDocumento().isBlank())throw new IllegalArgumentException("Identifique el cliente y documento para el comprobante local");
        if(serie.getTipo()==SerieComprobante.Tipo.FACTURA&&!v.getCliente().getDocumento().matches("\\d{11}"))throw new IllegalArgumentException("Factura local requiere documento RUC de 11 dígitos");
        var c=new Comprobante();c.setVenta(v);c.setSerie(serie);c.setNumero(serie.getSiguiente());serie.setSiguiente(Math.addExact(serie.getSiguiente(),1));c.setUsuario(s.ctx.usuario().getUsername());c.setClienteNombre(v.getCliente().getNombre());c.setClienteDocumento(v.getCliente().getDocumento());c.setSubtotal(v.getSubtotal());c.setDescuento(v.getDescuento());c.setBaseImponible(v.getBaseImponible());c.setImpuesto(v.getImpuesto());c.setTotal(v.getTotal());s.nuevo(c);s.auditar("COMPROBANTES","EMITIR_LOCAL",c.getId(),serie.getSerie()+"-"+c.getNumero());return c;
    }
    public Comprobante anular(Long id,Motivo d){s.iniciar();var c=s.bloquear(Comprobante.class,id);if(!c.getEstado().equals("EMITIDO_LOCAL"))throw new NegocioException("Comprobante ya anulado");c.setEstado("ANULADO_LOCAL");c.setMotivoAnulacion(d.motivo());s.auditar("COMPROBANTES","ANULAR_LOCAL",id,d.motivo());return c;}
}
