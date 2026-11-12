package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.RecepcionCompraRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.*;
import static com.panaderia.service.OperacionSoporte.dinero;

@Service @RequiredArgsConstructor @Transactional
public class CompraService {
    private final OperacionSoporte s;
    private final RecepcionCompraRepository recepciones;
    public Compra guardar(Long id,CompraEntrada d){
        s.iniciar(COMPRADOR);var c=id==null?new Compra():s.bloquear(Compra.class,id);
        if(c.getEstado()!=Compra.Estado.SOLICITUD)throw new NegocioException("Solo se edita una solicitud pendiente");
        var proveedor=s.obtener(Proveedor.class,d.proveedorId());s.activo(proveedor);c.setProveedor(proveedor);c.setMotivo(d.motivo());c.setFechaEsperada(d.fechaEsperada());
        c.setAlmacen(d.almacenId()==null?null:s.existencias.almacen(d.almacenId(),null));
        if(id==null)s.nuevo(c);c.getDetalles().clear();BigDecimal total=BigDecimal.ZERO;var ids=new HashSet<Long>();
        for(var item:d.items().stream().sorted(Comparator.comparing(CompraItem::insumoId)).toList()){
            if(!ids.add(item.insumoId()))throw new IllegalArgumentException("No repita insumos; agrupe su cantidad");
            var i=s.insumo(item.insumoId());if(!i.isActivo())throw new NegocioException("Insumo inactivo");
            var det=new DetalleCompra();det.setEmpresa(c.getEmpresa());det.setCompra(c);det.setInsumo(i);det.setCantidad(item.cantidad());det.setCostoUnitario(item.costoUnitario());det.setSubtotal(dinero(item.cantidad().multiply(item.costoUnitario())));c.getDetalles().add(det);total=total.add(det.getSubtotal());
        }
        c.setTotal(total);s.auditar("COMPRAS",id==null?"SOLICITAR":"EDITAR",c.getId(),"Total="+total);return c;
    }
    public Compra ordenar(Long id){s.iniciar(COMPRADOR);var c=s.bloquear(Compra.class,id);if(c.getEstado()!=Compra.Estado.SOLICITUD)throw new NegocioException("La compra no está en solicitud");s.activo(c.getProveedor());c.setEstado(Compra.Estado.ORDENADA);s.auditar("COMPRAS","ORDENAR",id,"Orden aprobada");return c;}
    public Compra recibir(Long id, RecepcionEntrada entrada) {
        s.iniciar(COMPRADOR, ALMACEN);
        var compra = s.bloquear(Compra.class, id);
        String solicitud = entrada == null || entrada.solicitudId() == null ? null : entrada.solicitudId().toString();
        String huella = solicitud == null ? null : HuellaOperacion.de(entrada);
        String usuario = s.ctx.usuario().getUsername();
        if (solicitud != null) {
            var anterior = recepciones.findByEmpresaIdAndCompraIdAndSolicitudId(s.ctx.empresaId(), id, solicitud);
            if (anterior.isPresent()) {
                if (!huella.equals(anterior.get().getHuella()) || !usuario.equals(anterior.get().getUsuario()))
                    throw new NegocioException("Esta solicitud ya corresponde a otra recepción");
                return compra;
            }
        }
        if (compra.getEstado() != Compra.Estado.ORDENADA && compra.getEstado() != Compra.Estado.PARCIAL)
            throw new NegocioException("La orden no tiene recepción pendiente");
        Long almacenId = entrada == null ? null : entrada.almacenId();
        if (almacenId == null && compra.getAlmacen() != null) almacenId = compra.getAlmacen().getId();
        var almacen = s.existencias.almacen(almacenId, null);
        var detalles = new LinkedHashMap<Long, DetalleCompra>();
        compra.getDetalles().forEach(d -> detalles.put(d.getId(), d));
        var items = entrada == null || entrada.items() == null
                ? detalles.values().stream().filter(d -> d.getPendiente().signum() > 0)
                        .map(d -> new RecepcionItem(d.getId(),d.getPendiente(),BigDecimal.ZERO,null,null,null)).toList()
                : entrada.items();
        if (items.isEmpty()) throw new IllegalArgumentException("Indique al menos una línea de recepción");

        var recepcion = new RecepcionCompra();
        recepcion.setCompra(compra);
        recepcion.setAlmacen(almacen);
        recepcion.setUsuario(usuario);
        recepcion.setSolicitudId(solicitud);
        recepcion.setHuella(huella);
        s.nuevo(recepcion);
        var vistos = new HashSet<Long>();
        for (var item : items) {
            var detalle = detalles.get(item.detalleId());
            if (detalle == null || !vistos.add(item.detalleId()))
                throw new IllegalArgumentException("La línea debe pertenecer a esta compra y aparecer una sola vez");
            var tramitada = item.aceptada().add(item.rechazada());
            if (tramitada.signum() <= 0 || tramitada.compareTo(detalle.getPendiente()) > 0)
                throw new NegocioException("La cantidad recibida o rechazada supera la pendiente de " + detalle.getInsumo().getNombre());
            if (item.rechazada().signum() > 0 && (item.motivoRechazo() == null || item.motivoRechazo().isBlank()))
                throw new IllegalArgumentException("Indique el motivo de las unidades rechazadas");
            boolean conLote = item.lote() != null || item.vencimiento() != null;
            if (conLote && item.aceptada().signum() == 0)
                throw new IllegalArgumentException("El lote corresponde a la cantidad aceptada");
            if (item.aceptada().signum() > 0) {
                var insumo = s.insumo(detalle.getInsumo().getId());
                if (!insumo.isActivo()) throw new NegocioException("Insumo inactivo");
                var stockAnterior = cero(insumo.getStockActual());
                var valor = stockAnterior.multiply(cero(insumo.getCostoUnitario()))
                        .add(item.aceptada().multiply(detalle.getCostoUnitario()));
                var lote = conLote ? new ExistenciasService.DatosLote(item.lote(), item.vencimiento()) : null;
                s.stockInsumo(insumo, almacen, item.aceptada(), lote, MovimientoExistencia.Tipo.ENTRADA,
                        "Recepción compra #" + id, "RECEPCION:" + recepcion.getId());
                insumo.setCostoUnitario(valor.divide(stockAnterior.add(item.aceptada()),2,RoundingMode.HALF_UP));
            }
            detalle.setRecibida(cero(detalle.getRecibida()).add(item.aceptada()));
            detalle.setRechazada(cero(detalle.getRechazada()).add(item.rechazada()));
            var linea = new DetalleRecepcionCompra();
            linea.setEmpresa(compra.getEmpresa());
            linea.setRecepcion(recepcion);
            linea.setDetalle(detalle);
            linea.setAceptada(item.aceptada());
            linea.setRechazada(item.rechazada());
            linea.setMotivoRechazo(item.motivoRechazo());
            linea.setLote(item.lote());
            linea.setVencimiento(item.vencimiento());
            recepcion.getItems().add(linea);
        }
        compra.setTotalAceptado(detalles.values().stream().map(d -> dinero(cero(d.getRecibida()).multiply(d.getCostoUnitario())))
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        boolean pendiente = detalles.values().stream().anyMatch(d -> d.getPendiente().signum() > 0);
        compra.setEstado(pendiente ? Compra.Estado.PARCIAL : Compra.Estado.RECIBIDA);
        s.auditar("COMPRAS","RECIBIR",id,"Recepción #" + recepcion.getId() + "; aceptado=" + compra.getTotalAceptado());
        return compra;
    }
    private static BigDecimal cero(BigDecimal n) {
        return n == null ? BigDecimal.ZERO : n;
    }
    @Transactional(readOnly=true)
    public List<RecepcionCompra> recepciones(Long id) {
        s.permiso(COMPRADOR, ALMACEN);
        s.obtener(Compra.class, id);
        var resultado = recepciones.findByEmpresaIdAndCompraIdOrderByIdDesc(s.ctx.empresaId(), id);
        resultado.forEach(r -> r.getItems().size());
        return resultado;
    }
    public Compra cancelar(Long id,Motivo d){s.iniciar(COMPRADOR);var c=s.bloquear(Compra.class,id);if(c.getEstado()!=Compra.Estado.ORDENADA&&c.getEstado()!=Compra.Estado.SOLICITUD)throw new NegocioException("Solo puede cancelar una compra sin recepciones");c.setEstado(Compra.Estado.CANCELADA);c.setMotivo(d.motivo());s.auditar("COMPRAS","CANCELAR",id,d.motivo());return c;}
    public PagoOperacion pagar(Long id,PagoEntrada d){
        s.iniciar(COMPRADOR);var c=s.bloquear(Compra.class,id);if(c.getEstado()!=Compra.Estado.RECIBIDA&&c.getEstado()!=Compra.Estado.PARCIAL)throw new NegocioException("Primero registre una recepción");
        if(d.monto().compareTo(c.getSaldo())>0)throw new NegocioException("El pago supera el saldo aceptado de la compra");
        var medio=s.configuracion(d.medioId(),ConfiguracionOperativa.Tipo.MEDIO_PAGO);validarReferencia(medio,d.referencia());
        if(d.cajaId()!=null)throw new IllegalArgumentException("El pago a proveedor no admite caja; registre el egreso de caja por separado");
        var p=new PagoOperacion();p.setCompra(c);p.setMedio(medio);p.setMonto(d.monto());p.setReferencia(d.referencia());p.setUsuario(s.ctx.usuario().getUsername());s.nuevo(p);c.setPagado(c.getPagado().add(d.monto()));s.auditar("COMPRAS","PAGAR",id,"Monto="+d.monto());return p;
    }
    static void validarReferencia(ConfiguracionOperativa medio,String referencia){if(medio.isRequiereReferencia()&&(referencia==null||referencia.isBlank()))throw new IllegalArgumentException("Este medio de pago requiere referencia de operación");}
}
