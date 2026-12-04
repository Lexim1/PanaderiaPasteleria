package com.panaderia.repository;
import com.panaderia.domain.*;
import jakarta.persistence.*;
import org.springframework.stereotype.Repository;
import java.util.*;

/** All public lookups require a tenant. Class arguments are server-owned, never request input. */
@Repository
public class OperacionRepository {
 @PersistenceContext private EntityManager em;
 public <T extends RegistroEmpresa> T guardar(T registro){if(registro.getId()==null)em.persist(registro);return registro;}
 public <T extends RegistroEmpresa> T obtener(Class<T> tipo,Long id,Long empresa,boolean bloqueo){
  var q=em.createQuery("select r from "+tipo.getSimpleName()+" r where r.id=:id and r.empresa.id=:empresa",tipo).setParameter("id",id).setParameter("empresa",empresa);
  if(bloqueo)q.setLockMode(LockModeType.PESSIMISTIC_WRITE);
  T resultado=q.getResultStream().findFirst().orElseThrow(()->new NoSuchElementException(tipo.getSimpleName()+" no encontrado"));
  cargarDetalle(resultado);return resultado;
 }
 public <T extends RegistroEmpresa> List<T> listar(Class<T> tipo,Long empresa){var registros=em.createQuery("select r from "+tipo.getSimpleName()+" r where r.empresa.id=:empresa order by r.id desc",tipo).setParameter("empresa",empresa).getResultList();registros.forEach(this::cargarDetalle);return registros;}
 // Explicit aggregate loading while the transaction is open; open-in-view remains disabled.
 private void cargarDetalle(RegistroEmpresa r){
  if(r instanceof Compra c)c.getDetalles().size();
  if(r instanceof Receta receta)receta.getIngredientes().size();
  if(r instanceof OrdenProduccion o){o.getConsumos().size();cargarDetalle(o.getReceta());}
  if(r instanceof Venta v)v.getDetalles().size();
  if(r instanceof Comprobante c)cargarDetalle(c.getVenta());
  if(r instanceof DevolucionVenta d){d.getDetalles().size();cargarDetalle(d.getVenta());}
  if(r instanceof NotaCredito n){cargarDetalle(n.getComprobante());cargarDetalle(n.getDevolucion());}
  if(r instanceof NotificacionPedido n)n.getPedido().getDetalles().size();
 }
 public void bloquearEmpresa(Long id){em.find(Empresa.class,id,LockModeType.PESSIMISTIC_WRITE);}
}
