package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.*;
import com.panaderia.repository.UsuarioRepository;
import com.panaderia.exception.NegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.security.SecureRandom;
import java.util.*;
import static com.panaderia.domain.Usuario.Rol.*;

@Service @RequiredArgsConstructor @Transactional
public class MaestrosService {
    private final OperacionSoporte s;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final AccesoService accesos;
    private final ModulosService modulos;

    public Cliente cliente(Long id,ClienteEntrada d){
        s.iniciar(CAJERO);var c=id==null?new Cliente():s.bloquear(Cliente.class,id);
        c.setNombre(d.nombre().trim());c.setDocumento(d.documento());c.setContacto(d.contacto());c.setDireccion(d.direccion());c.setActivo(d.activo());
        if(id==null)s.nuevo(c);s.auditar("CLIENTES",id==null?"CREAR":"EDITAR",c.getId(),"Datos de cliente actualizados");return c;
    }
    public Proveedor proveedor(Long id,ProveedorEntrada d){
        s.iniciar(COMPRADOR);var p=id==null?new Proveedor():s.bloquear(Proveedor.class,id);
        if(s.listar(Proveedor.class).stream().anyMatch(x->!Objects.equals(x.getId(),id)&&x.getDocumento().equalsIgnoreCase(d.documento().trim())))throw new NegocioException("Documento de proveedor duplicado");
        p.setTipoDocumento(d.tipoDocumento().trim());p.setDocumento(d.documento().trim());p.setNombre(d.nombre().trim());p.setContacto(d.contacto());p.setDireccion(d.direccion());p.setCondicionPago(d.condicionPago());p.setActivo(d.activo());
        if(id==null)s.nuevo(p);s.auditar("PROVEEDORES",id==null?"CREAR":"EDITAR",p.getId(),"Proveedor actualizado");return p;
    }
    public ConfiguracionOperativa configuracion(Long id,ConfigEntrada d){
        s.iniciar();var c=id==null?new ConfiguracionOperativa():s.bloquear(ConfiguracionOperativa.class,id);
        if(id!=null&&c.getTipo()!=d.tipo())throw new NegocioException("No se puede cambiar el tipo de configuración existente");
        if(id!=null&&!d.activo())s.existencias.validarDesactivacion(c);
        if(s.listar(ConfiguracionOperativa.class).stream().anyMatch(x->!Objects.equals(x.getId(),id)&&x.getTipo()==d.tipo()&&x.getNombre().equalsIgnoreCase(d.nombre().trim())))throw new NegocioException("Nombre duplicado para este tipo");
        c.setTipo(d.tipo());c.setNombre(d.nombre().trim());c.setActivo(d.activo());c.setAbreviatura(d.abreviatura());c.setClase(d.clase());c.setDireccion(d.direccion());c.setRequiereReferencia(d.requiereReferencia());
        boolean delivery=Boolean.TRUE.equals(d.deliveryHabilitado());
        if(d.tipo()==ConfiguracionOperativa.Tipo.SUCURSAL&&delivery&&!modulos.habilitado(s.ctx.empresaId(),Modulo.DELIVERY))throw new NegocioException("El módulo DELIVERY no está habilitado para su empresa");
        if(d.tipo()==ConfiguracionOperativa.Tipo.SUCURSAL)c.setDeliveryHabilitado(delivery);
        if(d.tipo()==ConfiguracionOperativa.Tipo.ZONA_DELIVERY){
            if(!modulos.habilitado(s.ctx.empresaId(),Modulo.DELIVERY))throw new NegocioException("El módulo DELIVERY no está habilitado para su empresa");
            if(d.tarifa()==null)throw new IllegalArgumentException("Indique la tarifa de la zona de delivery");
            c.setTarifa(d.tarifa());
        }
        if(d.tipo()==ConfiguracionOperativa.Tipo.ALMACEN||d.tipo()==ConfiguracionOperativa.Tipo.TURNO||d.tipo()==ConfiguracionOperativa.Tipo.ZONA_DELIVERY||d.tipo()==ConfiguracionOperativa.Tipo.RECURSO){
            if(d.sucursalId()==null)throw new IllegalArgumentException("Seleccione sucursal");
            var suc=s.configuracion(d.sucursalId(),ConfiguracionOperativa.Tipo.SUCURSAL);
            if(d.tipo()==ConfiguracionOperativa.Tipo.ZONA_DELIVERY&&!suc.isDeliveryHabilitado())throw new NegocioException("Habilite el delivery en la sucursal antes de crear zonas de entrega");
            if(id!=null&&c.getSucursal()!=null&&!c.getSucursal().getId().equals(suc.getId()))throw new NegocioException("La sucursal de una configuración existente no se puede cambiar");
            c.setSucursal(suc);
        }
        if(d.tipo()==ConfiguracionOperativa.Tipo.RECURSO)c.setCapacidadParalela(d.capacidadParalela()==null?1:d.capacidadParalela());
        if(d.tipo()==ConfiguracionOperativa.Tipo.TURNO){if(d.horaInicio()==null||d.horaFin()==null||d.horaInicio().equals(d.horaFin()))throw new IllegalArgumentException("Indique horas distintas para el turno");c.setHoraInicio(d.horaInicio());c.setHoraFin(d.horaFin());}
        if(d.tipo()==ConfiguracionOperativa.Tipo.UNIDAD&&(d.abreviatura()==null||d.abreviatura().isBlank()||d.clase()==null||d.clase().isBlank()))throw new IllegalArgumentException("Unidad requiere abreviatura y clase (masa, volumen o unidad)");
        if(id==null)s.nuevo(c);s.auditar("CONFIGURACION",id==null?"CREAR":"EDITAR",c.getId(),d.tipo()+": "+d.nombre());return c;
    }
    public void desactivar(String tipo,Long id){
        switch(tipo){
            case "clientes"->{s.iniciar(CAJERO);s.bloquear(Cliente.class,id).setActivo(false);}
            case "proveedores"->{s.iniciar();s.bloquear(Proveedor.class,id).setActivo(false);}
            case "configuracion"->{s.iniciar();var c=s.bloquear(ConfiguracionOperativa.class,id);s.existencias.validarDesactivacion(c);c.setActivo(false);}
            case "recetas"->{s.iniciar(PRODUCCION);s.bloquear(Receta.class,id).setActivo(false);}
            case "series"->{s.iniciar();s.bloquear(SerieComprobante.class,id).setActivo(false);}
            default->throw new IllegalArgumentException("Tipo no admite baja lógica");
        }
        s.auditar(tipo,"DESACTIVAR",id,"Baja lógica; se conserva historial");
    }
    public Empresa empresa(EmpresaEntrada d){s.iniciar();var e=s.ctx.usuario().getEmpresa();e.setRazonSocial(d.razonSocial());e.setNombreComercial(d.nombreComercial());s.auditar("EMPRESA","EDITAR",e.getId(),"Datos comerciales actualizados");return e;}
    public Map<String,Object> usuario(Long id,UsuarioEntrada d){
        s.iniciar();Usuario u=id==null?new Usuario():usuarios.findById(id).filter(x->x.getEmpresa().getId().equals(s.ctx.empresaId())).orElseThrow(()->new NoSuchElementException("Usuario no encontrado"));
        if(id!=null&&id.equals(s.ctx.usuario().getId())&&(!d.activo()||d.rol()!=ADMIN))throw new NegocioException("No puede desactivar su propia cuenta ni quitarse ADMIN");
        if(d.rol()==Usuario.Rol.SUPERADMIN)throw new NegocioException("El rol de superadministrador pertenece a la plataforma y no puede asignarse");
        if(id!=null&&u.isPrincipal()&&(!d.activo()||d.rol()!=ADMIN))throw new NegocioException("El administrador principal no puede desactivarse ni cambiar de rol; solo el proveedor lo gestiona");
        if(usuarios.findByUsername(d.username().trim()).filter(x->!Objects.equals(x.getId(),id)).isPresent())throw new NegocioException("Usuario ya registrado");
        if(id!=null&&!u.getUsername().equals(d.username().trim()))throw new NegocioException("El nombre de acceso existente no se puede cambiar");
        u.setEmpresa(s.ctx.usuario().getEmpresa());u.setUsername(d.username().trim());u.setNombres(d.nombres());u.setApellidos(d.apellidos());u.setRol(d.rol());u.setActivo(d.activo());
        String temporal=null;
        if(id==null){byte[] bytes=new byte[18];new SecureRandom().nextBytes(bytes);temporal=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);u.setPassword(encoder.encode(temporal));u.setCambioClavePendiente(true);}
        usuarios.save(u);s.auditar("USUARIOS",id==null?"CREAR":"EDITAR",u.getId(),"Rol="+d.rol()+", activo="+d.activo());var out=new LinkedHashMap<String,Object>(vistaUsuario(u));if(temporal!=null)out.put("claveTemporal",temporal);return out;
    }
    public void cambiarClave(ClaveEntrada d){var u=s.ctx.usuario();if(!u.isActivo()||u.getEmpresa()==null||!u.getEmpresa().isEstado()||!encoder.matches(d.actual(),u.getPassword()))throw new NegocioException("Contraseña actual incorrecta o cuenta inactiva");if(d.actual().equals(d.nueva()))throw new IllegalArgumentException("La nueva contraseña debe ser diferente");u.setPassword(encoder.encode(d.nueva()));u.setCambioClavePendiente(false);u.setClaveActualizadaEn(java.time.LocalDateTime.now());usuarios.save(u);s.auditar("USUARIOS","CAMBIAR_CLAVE",u.getId(),"Contraseña actualizada");accesos.registrar(u,AccesoUsuario.Evento.CLAVE_CAMBIADA,null,"El usuario cambió su contraseña");}
    @Transactional(readOnly=true) public List<Map<String,Object>> usuarios(){s.permiso();return usuarios.findByEmpresaId(s.ctx.empresaId()).stream().map(this::vistaUsuario).toList();}
    public Map<String,Object> vistaUsuario(Usuario u){return Map.of("id",u.getId(),"username",u.getUsername(),"nombres",Objects.toString(u.getNombres(),""),"apellidos",Objects.toString(u.getApellidos(),""),"rol",u.getRol(),"activo",u.isActivo(),"cambioClavePendiente",u.isCambioClavePendiente(),"principal",u.isPrincipal(),"bloqueado",u.estaBloqueado(),"correoVerificado",u.isCorreoVerificado());}
}
