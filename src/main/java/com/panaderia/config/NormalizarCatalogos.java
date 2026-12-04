package com.panaderia.config;

import com.panaderia.domain.*;
import com.panaderia.service.CatalogosMaestrosService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.*;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.panaderia.domain.ConfiguracionOperativa.Tipo.*;

/** Migración aditiva e idempotente: conserva los textos y existencias, relaciona el catálogo histórico por empresa. */
@Component @Order(Ordered.LOWEST_PRECEDENCE) @RequiredArgsConstructor
public class NormalizarCatalogos implements ApplicationRunner {
    private final EntityManager em;
    @Override @Transactional public void run(ApplicationArguments args){
        for(var empresa:em.createQuery("select e from Empresa e",Empresa.class).getResultList()){
            var catalogos=new ArrayList<>(em.createQuery("select c from ConfiguracionOperativa c where c.empresa.id=:empresa order by c.id",ConfiguracionOperativa.class).setParameter("empresa",empresa.getId()).getResultList());
            for(var p:em.createQuery("select p from Producto p where p.empresa.id=:empresa",Producto.class).setParameter("empresa",empresa.getId()).getResultList()){
                if(p.getCategoriaRegistro()==null&&!CatalogosMaestrosService.normalizar(p.getCategoria()).isBlank())p.setCategoriaRegistro(buscar(catalogos,empresa,CATEGORIA,p.getCategoria()));
                if(p.getUnidadVentaRegistro()==null&&!CatalogosMaestrosService.normalizar(p.getUnidadVenta()).isBlank())p.setUnidadVentaRegistro(buscar(catalogos,empresa,UNIDAD,p.getUnidadVenta()));
            }
            for(var i:em.createQuery("select i from Insumo i where i.empresa.id=:empresa",Insumo.class).setParameter("empresa",empresa.getId()).getResultList())if(i.getUnidadMedidaRegistro()==null&&!CatalogosMaestrosService.normalizar(i.getUnidadMedida()).isBlank())i.setUnidadMedidaRegistro(buscar(catalogos,empresa,UNIDAD,i.getUnidadMedida()));
        }
    }
    private ConfiguracionOperativa buscar(List<ConfiguracionOperativa> catalogos,Empresa empresa,ConfiguracionOperativa.Tipo tipo,String texto){
        String valor=CatalogosMaestrosService.normalizar(texto);
        for(var c:catalogos)if(c.getTipo()==tipo&&(CatalogosMaestrosService.normalizar(c.getNombre()).equals(valor)||tipo==UNIDAD&&CatalogosMaestrosService.normalizar(CatalogosMaestrosService.unidad(c)).equals(valor)))return c;
        // Datos previos que exceden el campo del catálogo se conservan para corrección manual, sin truncar nombres.
        if(texto.trim().length()>100)return null;
        var c=new ConfiguracionOperativa();c.setEmpresa(empresa);c.setTipo(tipo);c.setNombre(texto.trim());
        if(tipo==UNIDAD){c.setAbreviatura(texto.trim());c.setClase(Set.of("kg","g","mg","t","kilogramo","gramo").contains(valor)?"masa":Set.of("l","ml","litro","litros").contains(valor)?"volumen":"unidad");}
        em.persist(c);catalogos.add(c);return c;
    }
}
