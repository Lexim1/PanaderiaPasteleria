package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import java.math.*;
import java.util.*;

@Service @RequiredArgsConstructor
public class OperacionSoporte {
    final OperacionRepository repo;
    final EmpresaContexto ctx;
    final ProductoRepository productos;
    final InsumoRepository insumos;
    final MovimientoInsumoRepository movimientos;
    final ExistenciasService existencias;
    public Empresa ctxUsuarioEmpresa(){return ctx.usuario().getEmpresa();}
    public List<com.panaderia.dto.ProductoRespuesta> catalogoProductos(){return productos.findByEmpresaId(ctx.empresaId()).stream().map(com.panaderia.dto.ProductoRespuesta::desde).toList();}
    public List<com.panaderia.dto.InsumoRespuesta> catalogoInsumos(){return insumos.findByEmpresaId(ctx.empresaId()).stream().map(com.panaderia.dto.InsumoRespuesta::desde).toList();}
    public List<Map<String,Object>> valorizacionInsumos(){return insumos.findByEmpresaId(ctx.empresaId()).stream().map(i->{Map<String,Object> fila=new LinkedHashMap<>();fila.put("insumoId",i.getId());fila.put("nombre",i.getNombre());fila.put("stock",i.getStockActual());fila.put("costoUnitario",Optional.ofNullable(i.getCostoUnitario()).orElse(BigDecimal.ZERO));fila.put("valor",dinero(i.getStockActual().multiply(Optional.ofNullable(i.getCostoUnitario()).orElse(BigDecimal.ZERO))));fila.put("movimientos",movimientos.findByInsumo_Empresa_IdAndInsumo_IdOrderByFechaDesc(ctx.empresaId(),i.getId()).stream().map(com.panaderia.dto.MovimientoRespuesta::desde).toList());return fila;}).toList();}

    public void permiso(Usuario.Rol... roles) {
        var u=ctx.usuario();
        if(!u.isActivo() || u.getEmpresa()==null || !u.getEmpresa().isEstado() || u.isCambioClavePendiente())
            throw new AccessDeniedException("Cuenta no habilitada; cambie su contraseña si corresponde");
        if(!u.claveAdministrada() && u.isRequiereCorreo() && !u.isCorreoVerificado())
            throw new AccessDeniedException("Verifique su correo de recuperación antes de operar (POST /api/gestion/correo-recuperacion)");
        if(u.getRol()!=Usuario.Rol.ADMIN && Arrays.stream(roles).noneMatch(r->r==u.getRol()))
            throw new AccessDeniedException("Operación no autorizada para su rol");
    }
    public void iniciar(Usuario.Rol... roles){permiso(roles);repo.bloquearEmpresa(ctx.empresaId());}
    public <T extends RegistroEmpresa> T nuevo(T r){r.setEmpresa(ctx.usuario().getEmpresa());return repo.guardar(r);}
    public <T extends RegistroEmpresa> T obtener(Class<T> t,Long id){return repo.obtener(t,id,ctx.empresaId(),false);}
    public <T extends RegistroEmpresa> T bloquear(Class<T> t,Long id){return repo.obtener(t,id,ctx.empresaId(),true);}
    public <T extends RegistroEmpresa> List<T> listar(Class<T> t){return repo.listar(t,ctx.empresaId());}
    public void activo(RegistroEmpresa r){if(!r.isActivo())throw new NegocioException("El registro está inactivo");}
    public ConfiguracionOperativa configuracion(Long id,ConfiguracionOperativa.Tipo tipo){
        var c=obtener(ConfiguracionOperativa.class,id);activo(c);
        if(c.getTipo()!=tipo)throw new IllegalArgumentException("Se esperaba configuración de tipo "+tipo);
        return c;
    }
    public Producto producto(Long id){return productos.bloquear(id,ctx.empresaId()).orElseThrow(()->new NoSuchElementException("Producto no encontrado"));}
    public Insumo insumo(Long id){return insumos.bloquear(id,ctx.empresaId()).orElseThrow(()->new NoSuchElementException("Insumo no encontrado"));}
    public void stockProducto(Producto p,int diferencia,String motivo){
        stockProducto(p, null, diferencia, null, diferencia < 0 ? MovimientoExistencia.Tipo.SALIDA : MovimientoExistencia.Tipo.ENTRADA,
                motivo, null);
    }
    public void stockProducto(Producto p, ConfiguracionOperativa almacen, int diferencia, ExistenciasService.DatosLote lote,
                              MovimientoExistencia.Tipo tipo, String motivo, String referencia){
        int anterior = p.getStock();
        existencias.mover(ExistenciasService.Articulo.de(p), almacen, BigDecimal.valueOf(diferencia), lote, tipo, motivo, referencia);
        movimientoProducto(p, anterior, motivo);
    }
    public void devolverProducto(Producto p, int cantidad, String referencia, String motivo){
        int anterior = p.getStock();
        existencias.devolver(ExistenciasService.Articulo.de(p), BigDecimal.valueOf(cantidad), referencia, motivo);
        movimientoProducto(p, anterior, motivo);
    }
    public void devolverParcialProducto(Producto p,int cantidad,int previa,String referencia,String motivo){
        int anterior=p.getStock();existencias.devolverParcial(ExistenciasService.Articulo.de(p),cantidad,previa,referencia,motivo);movimientoProducto(p,anterior,motivo);
    }
    private void movimientoProducto(Producto p, int anterior, String motivo) {
        var m=new MovimientoProducto();m.setProducto(p);m.setCantidad(p.getStock()-anterior);m.setStockAnterior(anterior);
        m.setStockNuevo(p.getStock());m.setMotivo(motivo);m.setUsuario(ctx.usuario().getUsername());nuevo(m);
    }
    public void stockInsumo(Insumo i,BigDecimal diferencia,String motivo){
        stockInsumo(i, null, diferencia, null, diferencia.signum()<0 ? MovimientoExistencia.Tipo.SALIDA : MovimientoExistencia.Tipo.ENTRADA,
                motivo, null);
    }
    public void stockInsumo(Insumo i, ConfiguracionOperativa almacen, BigDecimal diferencia, ExistenciasService.DatosLote lote,
                            MovimientoExistencia.Tipo tipo, String motivo, String referencia) {
        existencias.mover(ExistenciasService.Articulo.de(i), almacen, diferencia, lote, tipo, motivo, referencia);
        var m=new MovimientoInsumo();m.setInsumo(i);m.setUsuario(ctx.usuario());
        m.setTipo(diferencia.signum()<0?MovimientoInsumo.Tipo.SALIDA:MovimientoInsumo.Tipo.ENTRADA);
        m.setCantidad(diferencia.abs());m.setMotivo(motivo);movimientos.save(m);
    }
    public void auditar(String modulo,String accion,Long id,String detalle){
        var a=new Auditoria();a.setUsuario(ctx.usuario().getUsername());a.setModulo(modulo);a.setAccion(accion);a.setRegistroId(id);a.setDetalle(detalle);nuevo(a);
    }
    public static BigDecimal dinero(BigDecimal n){return n.setScale(2,RoundingMode.HALF_UP);}
}
