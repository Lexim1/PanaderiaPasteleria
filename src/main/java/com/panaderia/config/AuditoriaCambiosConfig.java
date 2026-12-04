package com.panaderia.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.panaderia.domain.*;
import jakarta.annotation.PostConstruct;
import jakarta.persistence.EntityManagerFactory;
import lombok.RequiredArgsConstructor;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.*;
import org.hibernate.persister.entity.EntityPersister;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import java.time.*;
import java.util.*;

/** Captura cambios de entidades de negocio en la misma transacción. No usa EntityManager dentro de un flush. */
@Component @RequiredArgsConstructor
public class AuditoriaCambiosConfig implements PostUpdateEventListener,PostInsertEventListener,PostDeleteEventListener {
    private final EntityManagerFactory emf;
    private final ObjectMapper json;
    private static final Set<String> OMITIR=Set.of("version","creado","fechaCreacion","password","huellaPos","codigoHash","contenido","intentosFallidos","ultimoAcceso","bloqueadoHasta","claveActualizadaEn");
    @PostConstruct void registrar(){var registro=emf.unwrap(SessionFactoryImplementor.class).getServiceRegistry().getService(EventListenerRegistry.class);registro.appendListeners(EventType.POST_UPDATE,this);registro.appendListeners(EventType.POST_INSERT,this);registro.appendListeners(EventType.POST_DELETE,this);}
    @Override public boolean requiresPostCommitHandling(EntityPersister p){return false;}
    @Override public void onPostUpdate(PostUpdateEvent e){registrar(e.getEntity(),e.getId(),e.getPersister(),e.getOldState(),e.getState(),"ACTUALIZAR_VALORES",e.getSession());}
    @Override public void onPostInsert(PostInsertEvent e){registrar(e.getEntity(),e.getId(),e.getPersister(),null,e.getState(),"CREAR_VALORES",e.getSession());}
    @Override public void onPostDelete(PostDeleteEvent e){registrar(e.getEntity(),e.getId(),e.getPersister(),e.getDeletedState(),null,"ELIMINAR_VALORES",e.getSession());}
    private void registrar(Object entidad,Object identificador,EntityPersister persister,Object[] anterior,Object[] actual,String accion,org.hibernate.engine.spi.SharedSessionContractImplementor sesion){
        if(entidad instanceof Auditoria||entidad instanceof AccesoUsuario||entidad instanceof TokenSeguridad||entidad instanceof NotificacionCorreo)return;
        Empresa empresa=entidad instanceof RegistroEmpresa r?r.getEmpresa():entidad instanceof Producto p?p.getEmpresa():entidad instanceof Insumo i?i.getEmpresa():entidad instanceof Pedido p?p.getEmpresa():entidad instanceof Usuario u?u.getEmpresa():entidad instanceof Empresa e?e:null;
        if(empresa==null||empresa.getId()==null||!(identificador instanceof Number))return;
        var antes=estado(persister.getPropertyNames(),anterior);var despues=estado(persister.getPropertyNames(),actual);
        if(anterior!=null&&actual!=null){var iguales=new HashSet<>(antes.keySet());iguales.removeIf(k->!Objects.equals(antes.get(k),despues.get(k)));iguales.forEach(k->{antes.remove(k);despues.remove(k);});}
        if(antes.isEmpty()&&despues.isEmpty())return;
        try{
            String a=json.writeValueAsString(antes),d=json.writeValueAsString(despues);var auth=SecurityContextHolder.getContext().getAuthentication();String usuario=auth==null||!auth.isAuthenticated()?"SISTEMA":auth.getName();
            String nombre=org.hibernate.Hibernate.getClass(entidad).getSimpleName();long empresaId=empresa.getId(),id=((Number)identificador).longValue();String detalle="Campos: "+String.join(", ",actual==null?antes.keySet():despues.keySet());
            sesion.doWork(con->{try(var st=con.prepareStatement("INSERT INTO auditoria (activo,creado,version,empresa_id,usuario,modulo,accion,registro_id,detalle,estado_anterior,estado_actual) VALUES (1,?,0,?,?,?,?,?,?,?,?)")){
                st.setObject(1,LocalDateTime.now());st.setLong(2,empresaId);st.setString(3,usuario);st.setString(4,nombre);st.setString(5,accion);st.setLong(6,id);st.setString(7,detalle);st.setString(8,a);st.setString(9,d);st.executeUpdate();}});
        }catch(Exception e){throw new IllegalStateException("No se pudo registrar la auditoría de la operación",e);}
    }
    private Map<String,Object> estado(String[] nombres,Object[] valores){
        var m=new LinkedHashMap<String,Object>();if(valores==null)return m;
        for(int i=0;i<nombres.length;i++){
            String k=nombres[i];Object v=valores[i];if(OMITIR.contains(k)||v instanceof Collection<?>||v instanceof Map<?,?>||v instanceof byte[])continue;
            if(v==null||v instanceof String||v instanceof Number||v instanceof Boolean)m.put(k,v);
            else if(v instanceof Enum<?> e)m.put(k,e.name());
            else if(v instanceof java.time.temporal.TemporalAccessor||v instanceof java.util.Date)m.put(k,v.toString());
            else try{Object id=emf.getPersistenceUnitUtil().getIdentifier(v);if(id!=null)m.put(k+"Id",id);}catch(IllegalArgumentException ignorada){/* no es un valor auditable */}
        }return m;
    }
}
