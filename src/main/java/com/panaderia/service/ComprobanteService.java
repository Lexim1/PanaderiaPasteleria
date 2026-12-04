package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.exception.NegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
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
        validarReceptor(serie.getTipo(),v.getTotal(),v.getCliente()==null?null:v.getCliente().getDocumento());
        if(v.getDetalles().isEmpty()||v.getTotal().signum()<=0)throw new NegocioException("La venta no tiene detalle o importe para emitir");
        var c=new Comprobante();c.setVenta(v);c.setSerie(serie);c.setNumero(serie.getSiguiente());serie.setSiguiente(Math.addExact(serie.getSiguiente(),1));c.setUsuario(s.ctx.usuario().getUsername());c.setClienteNombre(v.getCliente()==null?"CONSUMIDOR FINAL":v.getCliente().getNombre());c.setClienteDocumento(v.getCliente()==null?null:v.getCliente().getDocumento());c.setClienteDireccion(v.getCliente()==null?null:v.getCliente().getDireccion());c.setSubtotal(v.getSubtotal());c.setDescuento(v.getDescuento());c.setBaseImponible(v.getBaseImponible());c.setImpuesto(v.getImpuesto());c.setTotal(v.getTotal());
        var e=s.ctxUsuarioEmpresa();c.setEmisorRuc(e.getRuc());c.setEmisorNombre(e.getRazonSocial());c.setEmisorComercial(e.getNombreComercial());c.setSucursalNombre(v.getSucursal().getNombre());c.setEmisorDireccion(v.getSucursal().getDireccion());
        for(var l:v.getDetalles())c.getLineas().add(new LineaComprobante(l.getProducto().getId(),l.getProducto().getCodigo(),l.getNombreVendido()==null?l.getProducto().getNombre():l.getNombreVendido(),l.getProducto().getUnidadVenta(),l.getCantidad(),l.getPrecioUnitario(),l.getSubtotal()));
        c.setCreado(c.getCreado().truncatedTo(java.time.temporal.ChronoUnit.MICROS));c.setHuellaContenido(huella(c));s.nuevo(c);s.auditar("COMPROBANTES","EMITIR_LOCAL",c.getId(),serie.getSerie()+"-"+c.getNumero());return c;
    }
    /** La repetición de la misma solicitud devuelve el mismo documento y no consume otro correlativo. */
    public Comprobante boleta(ComprobanteEntrada d){
        s.iniciar(CAJERO);var serie=s.obtener(SerieComprobante.class,d.serieId());
        if(serie.getTipo()!=SerieComprobante.Tipo.BOLETA)throw new IllegalArgumentException("Seleccione una serie de BOLETA");
        var anterior=s.listar(Comprobante.class).stream().filter(c->c.getVenta().getId().equals(d.ventaId())).findFirst();
        if(anterior.isPresent()){
            var c=anterior.get();
            if(!c.getSerie().getId().equals(d.serieId())||!"EMITIDO_LOCAL".equals(c.getEstado()))throw new NegocioException("La venta ya tiene otro comprobante o un documento anulado");
            return c;
        }
        return emitir(d);
    }
    public static void validarReceptor(SerieComprobante.Tipo tipo,BigDecimal total,String documento){
        String doc=documento==null?"":documento.trim();
        if(tipo==SerieComprobante.Tipo.FACTURA&&!doc.matches("\\d{11}"))throw new IllegalArgumentException("Factura requiere documento RUC de 11 dígitos");
        if(tipo==SerieComprobante.Tipo.BOLETA&&total.compareTo(new BigDecimal("700"))>0&&doc.isBlank())throw new IllegalArgumentException("Boleta mayor a S/ 700 requiere identificar al cliente y su documento");
    }
    public static String huella(Comprobante c){
        try{
            var b=new StringBuilder();
            for(Object v:Arrays.asList(c.getSerie().getSerie(),c.getSerie().getTipo(),c.getNumero(),c.getCreado(),c.getEmisorRuc(),c.getEmisorNombre(),c.getEmisorComercial(),c.getSucursalNombre(),c.getEmisorDireccion(),c.getClienteNombre(),c.getClienteDocumento(),c.getClienteDireccion(),c.getUsuario(),c.getSubtotal(),c.getDescuento(),c.getBaseImponible(),c.getImpuesto(),c.getTotal()))parte(b,v);
            for(var l:c.getLineas())for(Object v:Arrays.asList(l.getProductoId(),l.getCodigo(),l.getDescripcion(),l.getUnidad(),l.getCantidad(),l.getPrecioUnitario(),l.getImporte()))parte(b,v);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b.toString().getBytes(StandardCharsets.UTF_8)));
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static void parte(StringBuilder b,Object v){String t=v instanceof BigDecimal d?d.stripTrailingZeros().toPlainString():Objects.toString(v,"");b.append(t.length()).append(':').append(t);}
    public Comprobante anular(Long id,Motivo d){s.iniciar();var c=s.bloquear(Comprobante.class,id);if(!c.getEstado().equals("EMITIDO_LOCAL"))throw new NegocioException("Comprobante ya anulado");c.setEstado("ANULADO_LOCAL");c.setMotivoAnulacion(d.motivo());s.auditar("COMPROBANTES","ANULAR_LOCAL",id,d.motivo());return c;}
}
