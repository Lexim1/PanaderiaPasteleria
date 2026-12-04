package com.panaderia.config;

import com.panaderia.domain.*;
import com.panaderia.service.ModulosService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

/** Datos de práctica optativos. No se ejecuta en el VPS ni fuera del perfil local. Nunca restablece cuentas existentes. */
@Component @Profile("local") @org.springframework.core.annotation.Order(100) @RequiredArgsConstructor
public class DemostracionLocal implements ApplicationRunner {
    private final EntityManager em;
    private final PasswordEncoder encoder;
    private final ModulosService modulos;
    @Override @Transactional public void run(ApplicationArguments args){
        if(!em.createQuery("select e.id from Empresa e where e.ruc=:r",Long.class).setParameter("r","DEMO-LOCAL-2026").getResultList().isEmpty())return;
        var e=new Empresa();e.setRuc("DEMO-LOCAL-2026");e.setRazonSocial("Panadería y Pastelería de Demostración");e.setNombreComercial("Mi Panadería · Local");e.setCreadaEn(LocalDateTime.now());e.aplicarEstado(EstadoEmpresa.ACTIVA,"Entorno local de práctica");em.persist(e);modulos.sembrar(e);
        var admin=usuario(e,"admin.local","Administrador","AdminLocal2026!",Usuario.Rol.ADMIN);admin.setPrincipal(true);
        usuario(e,"cajero.local","Cajero","CajeroLocal2026!",Usuario.Rol.CAJERO);
        var panadero=usuario(e,"panadero.local","Panadero","PanaderoLocal2026!",Usuario.Rol.PANADERO);
        usuario(e,"produccion.local","Encargado de producción","ProduccionLocal2026!",Usuario.Rol.PRODUCCION);
        usuario(e,"repartidor.local","Repartidor","RepartidorLocal2026!",Usuario.Rol.REPARTIDOR);
        usuario(null,"superadmin.local","Dueño del sistema local","SuperadminLocal2026!",Usuario.Rol.SUPERADMIN);
        var suc=config(e,ConfiguracionOperativa.Tipo.SUCURSAL,"Sucursal principal",null);suc.setDireccion("Dirección de demostración");suc.setDeliveryHabilitado(true);
        var almacen=config(e,ConfiguracionOperativa.Tipo.ALMACEN,"Almacén y mostrador",suc);
        var turno=config(e,ConfiguracionOperativa.Tipo.TURNO,"Turno del día",suc);turno.setHoraInicio(LocalTime.of(6,0));turno.setHoraFin(LocalTime.of(22,0));
        var efectivo=config(e,ConfiguracionOperativa.Tipo.MEDIO_PAGO,"Efectivo",null);efectivo.setClase("EFECTIVO");
        for(String nombre:List.of("Yape / Plin","Transferencia","Tarjeta")){var medio=config(e,ConfiguracionOperativa.Tipo.MEDIO_PAGO,nombre,null);medio.setClase("DIGITAL");medio.setRequiereReferencia(true);}
        for(String nombre:List.of("Panadería","Pastelería","Bebidas"))config(e,ConfiguracionOperativa.Tipo.CATEGORIA,nombre,null);
        var kg=config(e,ConfiguracionOperativa.Tipo.UNIDAD,"Kilogramo",null);kg.setAbreviatura("kg");kg.setClase("MASA");
        var zona=config(e,ConfiguracionOperativa.Tipo.ZONA_DELIVERY,"Zona cercana",suc);zona.setTarifa(new BigDecimal("5.00"));
        var impuesto=new ConfiguracionTributaria();impuesto.setEmpresa(e);impuesto.setPorcentaje(new BigDecimal("18"));impuesto.setIncluido(true);impuesto.setVigenteDesde(LocalDateTime.of(2020,1,1,0,0));impuesto.setMotivo("IGV de demostración incluido en precios");impuesto.setUsuario(admin.getUsername());em.persist(impuesto);
        var politica=new PoliticaNegocio();politica.setEmpresa(e);politica.setNotificarPedidos(true);em.persist(politica);
        var serie=new SerieComprobante();serie.setEmpresa(e);serie.setTipo(SerieComprobante.Tipo.BOLETA);serie.setSerie("B001");serie.setSucursal(suc);em.persist(serie);
        var factura=new SerieComprobante();factura.setEmpresa(e);factura.setTipo(SerieComprobante.Tipo.FACTURA);factura.setSerie("F001");factura.setSucursal(suc);em.persist(factura);
        var cliente=new Cliente();cliente.setEmpresa(e);cliente.setNombre("Cliente de demostración");cliente.setDocumento("80000001");cliente.setContacto("cliente@example.test");cliente.setDireccion("Dirección de prueba");em.persist(cliente);
        var proveedor=new Proveedor();proveedor.setEmpresa(e);proveedor.setTipoDocumento("OTRO");proveedor.setDocumento("DEMO-PROVEEDOR");proveedor.setNombre("Proveedor de insumos · Demostración");proveedor.setCondicionPago("Contado");em.persist(proveedor);
        var harina=insumo(e,almacen,"H001","Harina de trigo","100","4.00",admin.getUsername());
        insumo(e,almacen,"A001","Azúcar","40","3.50",admin.getUsername());insumo(e,almacen,"M001","Mantequilla","15","18.00",admin.getUsername());
        var pan=producto(e,almacen,"P001","Pan francés","Panadería","0.50",80,admin.getUsername());
        producto(e,almacen,"P002","Pan integral","Panadería","1.00",40,admin.getUsername());producto(e,almacen,"P003","Croissant","Panadería","3.50",24,admin.getUsername());
        producto(e,almacen,"D001","Alfajor","Pastelería","2.50",30,admin.getUsername());
        var torta=producto(e,almacen,"T001","Torta de chocolate","Pastelería","45.00",8,admin.getUsername());torta.setPresentacion("Entera");
        var porcion=producto(e,almacen,"T002","Torta de chocolate","Pastelería","6.00",16,admin.getUsername());porcion.setProductoPadre(torta);porcion.setPresentacion("Porción");
        var cafe=producto(e,almacen,"B001","Café","Bebidas","4.00",30,admin.getUsername());cafe.setTipo(Producto.Tipo.REVENTA);
        var receta=new Receta();receta.setEmpresa(e);receta.setProducto(pan);receta.setNombre("Masa de pan francés");receta.setRendimiento(BigDecimal.TEN);receta.setMinutos(60);receta.setMinutosHorneado(20);receta.setNumeroVersion(1);receta.setProcedimiento("Preparar masa, reposar, formar y hornear.");em.persist(receta);
        var ingrediente=new IngredienteReceta();ingrediente.setEmpresa(e);ingrediente.setReceta(receta);ingrediente.setInsumo(harina);ingrediente.setCantidad(new BigDecimal("1.50"));receta.getIngredientes().add(ingrediente);em.persist(ingrediente);
        var orden=new OrdenProduccion();orden.setEmpresa(e);orden.setReceta(receta);orden.setCantidad(20);orden.setFecha(LocalDate.now());orden.setTrabajador(panadero);orden.setResponsable(panadero.getUsername());orden.setSucursal(suc);orden.setAlmacenOrigen(almacen);orden.setAlmacenDestino(almacen);em.persist(orden);
    }
    private Usuario usuario(Empresa e,String nombre,String nombres,String clave,Usuario.Rol rol){
        var existentes=em.createQuery("select u from Usuario u where u.username=:u",Usuario.class).setParameter("u",nombre).getResultList();if(!existentes.isEmpty())return existentes.get(0);
        var u=new Usuario();u.setEmpresa(e);u.setUsername(nombre);u.setNombres(nombres);u.setApellidos("Local");u.setRol(rol);u.setPassword(encoder.encode(clave));u.setCambioClavePendiente(false);u.setClaveActualizadaEn(LocalDateTime.now());em.persist(u);return u;
    }
    private ConfiguracionOperativa config(Empresa e,ConfiguracionOperativa.Tipo tipo,String nombre,ConfiguracionOperativa suc){var c=new ConfiguracionOperativa();c.setEmpresa(e);c.setTipo(tipo);c.setNombre(nombre);c.setSucursal(suc);em.persist(c);return c;}
    private Producto producto(Empresa e,ConfiguracionOperativa almacen,String codigo,String nombre,String categoria,String precio,int cantidad,String usuario){
        var p=new Producto();p.setEmpresa(e);p.setCodigo(codigo);p.setNombre(nombre);p.setCategoria(categoria);p.setUnidadVenta("unidad");p.setPrecio(new BigDecimal(precio));p.setStock(cantidad);p.setStockMinimo(5);p.setVidaUtilDias(2);em.persist(p);
        var ex=new ExistenciaAlmacen();ex.setEmpresa(e);ex.setAlmacen(almacen);ex.setProducto(p);ex.setCantidad(BigDecimal.valueOf(cantidad));em.persist(ex);movimiento(ex,cantidad,usuario);return p;
    }
    private Insumo insumo(Empresa e,ConfiguracionOperativa almacen,String codigo,String nombre,String cantidad,String costo,String usuario){
        var i=new Insumo();i.setEmpresa(e);i.setCodigo(codigo);i.setNombre(nombre);i.setUnidadMedida("kg");i.setStockActual(new BigDecimal(cantidad));i.setStockMinimo(BigDecimal.TEN);i.setCostoUnitario(new BigDecimal(costo));em.persist(i);
        var ex=new ExistenciaAlmacen();ex.setEmpresa(e);ex.setAlmacen(almacen);ex.setInsumo(i);ex.setCantidad(i.getStockActual());em.persist(ex);movimiento(ex,i.getStockActual().intValueExact(),usuario);return i;
    }
    private void movimiento(ExistenciaAlmacen e,int cantidad,String usuario){var m=new MovimientoExistencia();m.setEmpresa(e.getEmpresa());m.setExistencia(e);m.setDiferencia(BigDecimal.valueOf(cantidad));m.setSaldo(e.getCantidad());m.setTipo(MovimientoExistencia.Tipo.INICIAL);m.setMotivo("Saldo inicial de demostración local");m.setUsuario(usuario);em.persist(m);}
}
