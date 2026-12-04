package com.panaderia.service;

import com.panaderia.domain.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.CAJERO;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class DocumentoComprobanteService {
    private final OperacionSoporte s;
    public record Linea(String codigo,String descripcion,String unidad,int cantidad,BigDecimal precioUnitario,BigDecimal importe){}
    public record Documento(Long id,Long ventaId,String tipo,String numero,LocalDateTime fecha,String emisorRuc,String emisorNombre,
        String nombreComercial,String direccion,String sucursal,String clienteNombre,String clienteDocumento,String clienteDireccion,
        String usuario,String estado,String motivoAnulacion,List<Linea> lineas,BigDecimal subtotal,BigDecimal descuento,
        BigDecimal baseImponible,BigDecimal impuesto,BigDecimal total,String moneda,String estadoTributario,
        boolean aceptadoSunat,boolean detalleCongelado,Boolean integridadCorrecta,String huella,String aviso){}
    public Documento obtener(Long id){
        s.permiso(CAJERO);var c=s.obtener(Comprobante.class,id);boolean congelado=c.getHuellaContenido()!=null;
        var lineas=congelado?c.getLineas().stream().map(l->new Linea(l.getCodigo(),l.getDescripcion(),l.getUnidad(),l.getCantidad(),l.getPrecioUnitario(),l.getImporte())).toList():c.getVenta().getDetalles().stream().map(l->new Linea(l.getProducto().getCodigo(),Objects.toString(l.getNombreVendido(),l.getProducto().getNombre()),l.getProducto().getUnidadVenta(),l.getCantidad(),l.getPrecioUnitario(),l.getSubtotal())).toList();
        String aviso="Documento interno. NO enviado a SUNAT; no tiene aceptación tributaria ni CDR.";
        if(!congelado)aviso+=" Registro anterior a la conservación del detalle; los datos del emisor y catálogo no fueron congelados al emitir.";
        Boolean integro=congelado?c.getHuellaContenido().equals(ComprobanteService.huella(c)):null;
        if(Boolean.FALSE.equals(integro))aviso+=" ALERTA: el contenido no coincide con su huella de emisión.";
        var e=c.getEmpresa();
        return new Documento(c.getId(),c.getVenta().getId(),c.getSerie().getTipo().name(),c.getSerie().getSerie()+"-"+String.format(Locale.ROOT,"%08d",c.getNumero()),c.getCreado(),congelado?c.getEmisorRuc():e.getRuc(),congelado?c.getEmisorNombre():e.getRazonSocial(),congelado?c.getEmisorComercial():e.getNombreComercial(),congelado?c.getEmisorDireccion():c.getVenta().getSucursal().getDireccion(),congelado?c.getSucursalNombre():c.getVenta().getSucursal().getNombre(),c.getClienteNombre(),c.getClienteDocumento(),c.getClienteDireccion(),c.getUsuario(),c.getEstado(),c.getMotivoAnulacion(),lineas,c.getSubtotal(),c.getDescuento(),c.getBaseImponible(),c.getImpuesto(),c.getTotal(),"PEN","NO_ENVIADO",false,congelado,integro,c.getHuellaContenido(),aviso);
    }
}
