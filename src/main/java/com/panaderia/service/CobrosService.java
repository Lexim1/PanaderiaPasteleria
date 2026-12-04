package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.PagoEntrada;
import com.panaderia.exception.NegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.*;

/** Se invoca con una transacción abierta y el bloqueo de empresa adquirido. */
@Service @RequiredArgsConstructor
public class CobrosService {
    private final OperacionSoporte s;
    private final ModulosService modulos;
    private final PermisosService permisos;

    public Caja caja(Long id,Long sucursalId){
        if(id==null)throw new NegocioException("Seleccione una caja abierta para el efectivo");
        if(!modulos.habilitado(s.ctx.empresaId(),Modulo.CAJA))throw new NegocioException("Caja no habilitada");
        permisos.exigir(s.ctx.usuario(),Modulo.CAJA,true);
        var c=s.bloquear(Caja.class,id);
        if(c.getCierre()!=null)throw new NegocioException("Caja cerrada; no se modifica su cierre histórico");
        if(!s.ctx.admin()&&!c.getUsuario().equals(s.ctx.usuario().getUsername()))throw new org.springframework.security.access.AccessDeniedException("Caja de otro usuario");
        if(sucursalId!=null&&!c.getSucursal().getId().equals(sucursalId))throw new NegocioException("Caja de otra sucursal");
        return c;
    }
    public ConfiguracionOperativa medio(PagoEntrada d){
        if(d==null||d.monto()==null||d.monto().signum()<=0)throw new IllegalArgumentException("Indique un pago positivo");
        var m=s.configuracion(d.medioId(),ConfiguracionOperativa.Tipo.MEDIO_PAGO);
        if("CREDITO".equalsIgnoreCase(m.getClase()))throw new IllegalArgumentException("Crédito es una condición de venta, no un abono recibido");
        CompraService.validarReferencia(m,d.referencia());
        return m;
    }
    public Caja afectar(PagoEntrada d,ConfiguracionOperativa medio,Long sucursalId,boolean ingreso){
        if(!"EFECTIVO".equalsIgnoreCase(medio.getClase())){
            if(d.cajaId()!=null)throw new IllegalArgumentException("Omita cajaId en pagos digitales");return null;
        }
        if(d.cajaId()==null&&!modulos.habilitado(s.ctx.empresaId(),Modulo.CAJA))return null;
        var c=caja(d.cajaId(),sucursalId);var saldo=c.getSaldoEsperado().add(ingreso?d.monto():d.monto().negate());
        if(saldo.signum()<0)throw new NegocioException("Efectivo insuficiente en caja");c.setSaldoEsperado(saldo);return c;
    }
    public PagoOperacion pagoVenta(Venta v,PagoEntrada d){
        var medio=medio(d);
        if(!"EFECTIVO".equalsIgnoreCase(medio.getClase())&&d.referencia()!=null&&!d.referencia().isBlank()
                &&s.listar(PagoOperacion.class).stream().anyMatch(p->p.isActivo()&&p.getMedio().getId().equals(medio.getId())&&d.referencia().trim().equalsIgnoreCase(Objects.toString(p.getReferencia(),""))))
            throw new NegocioException("La referencia digital ya está registrada; verifique el pago");
        var p=new PagoOperacion();p.setVenta(v);p.setMedio(medio);p.setMonto(d.monto());p.setReferencia(d.referencia()==null?null:d.referencia().trim());
        p.setUsuario(s.ctx.usuario().getUsername());p.setCaja(afectar(d,medio,v.getSucursal().getId(),true));
        p.setConciliacion("EFECTIVO".equalsIgnoreCase(medio.getClase())?"NO_APLICA":"PENDIENTE");s.nuevo(p);return p;
    }
    public static BigDecimal devuelto(Venta v){return Objects.requireNonNullElse(v.getDevuelto(),BigDecimal.ZERO);}
    public static BigDecimal saldo(Venta v){return v.getTotal().subtract(devuelto(v)).subtract(v.getPagado()).max(BigDecimal.ZERO);}
}
