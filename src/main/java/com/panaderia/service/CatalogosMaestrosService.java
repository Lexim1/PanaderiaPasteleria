package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.ConfigEntrada;
import com.panaderia.exception.NegocioException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import static com.panaderia.domain.ConfiguracionOperativa.Tipo.*;

/** Referencias de catálogo siempre de la empresa autenticada. No crea datos a partir del formulario de un artículo. */
@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class CatalogosMaestrosService {
    private final OperacionSoporte s;
    public static String normalizar(String v){return v==null?"":v.trim().toLowerCase(Locale.ROOT);}
    public static String unidad(ConfiguracionOperativa c){return c.getAbreviatura()==null||c.getAbreviatura().isBlank()?c.getNombre():c.getAbreviatura();}
    public List<ConfiguracionOperativa> listar(ConfiguracionOperativa.Tipo tipo){
        return s.listar(ConfiguracionOperativa.class).stream().filter(c->c.getTipo()==tipo).sorted(Comparator.comparing(ConfiguracionOperativa::getNombre,String.CASE_INSENSITIVE_ORDER)).toList();
    }
    private ConfiguracionOperativa resolver(ConfiguracionOperativa.Tipo tipo,Long id,String texto,ConfiguracionOperativa anterior){
        ConfiguracionOperativa c;
        if(id!=null)c=s.obtener(ConfiguracionOperativa.class,id);
        else{
            if(texto==null||texto.isBlank())throw new NegocioException("Seleccione "+(tipo==CATEGORIA?"una categoría":"una unidad de medida")+" registrada por el administrador");
            c=listar(tipo).stream().filter(x->normalizar(x.getNombre()).equals(normalizar(texto))||tipo==UNIDAD&&normalizar(unidad(x)).equals(normalizar(texto))).findFirst()
                .orElseThrow(()->new NegocioException("La "+(tipo==CATEGORIA?"categoría":"unidad")+" no está registrada. Créela primero en Administración"));
        }
        if(c.getTipo()!=tipo)throw new NegocioException("El registro seleccionado no corresponde a "+tipo);
        if(!c.isActivo()&&(anterior==null||!Objects.equals(anterior.getId(),c.getId())))throw new NegocioException("El registro seleccionado está inactivo");
        if(id!=null&&texto!=null&&!texto.isBlank()&&!normalizar(texto).equals(normalizar(c.getNombre()))&&!(tipo==UNIDAD&&normalizar(texto).equals(normalizar(unidad(c)))))
            throw new NegocioException("El identificador y el nombre del catálogo no coinciden");
        return c;
    }
    public void producto(Producto p,Long categoriaId,String categoria,Long unidadId,String textoUnidad){
        var c=resolver(CATEGORIA,categoriaId,categoria,p.getCategoriaRegistro());
        var u=resolver(UNIDAD,unidadId,textoUnidad,p.getUnidadVentaRegistro());
        validarUnidadInmutable(p.getId(),p.getUnidadVentaRegistro(),p.getUnidadVenta(),u);
        p.setCategoriaRegistro(c);p.setCategoria(c.getNombre());p.setUnidadVentaRegistro(u);p.setUnidadVenta(unidad(u));
    }
    public void insumo(Insumo i,Long unidadId,String textoUnidad){
        var u=resolver(UNIDAD,unidadId,textoUnidad,i.getUnidadMedidaRegistro());
        validarUnidadInmutable(i.getId(),i.getUnidadMedidaRegistro(),i.getUnidadMedida(),u);
        i.setUnidadMedidaRegistro(u);i.setUnidadMedida(unidad(u));
    }
    private void validarUnidadInmutable(Long articuloId,ConfiguracionOperativa anterior,String texto,ConfiguracionOperativa nueva){
        if(articuloId==null)return;
        boolean misma=anterior!=null?Objects.equals(anterior.getId(),nueva.getId()):normalizar(texto).equals(normalizar(unidad(nueva)))||normalizar(texto).equals(normalizar(nueva.getNombre()));
        if(!misma)throw new NegocioException("La unidad base de un artículo registrado no se puede cambiar. Cree otro artículo o presentación para conservar el inventario y el historial");
    }
    private boolean referencia(ConfiguracionOperativa c,ConfiguracionOperativa ref,String texto){return ref!=null?Objects.equals(c.getId(),ref.getId()):normalizar(texto).equals(normalizar(c.getNombre()))||c.getTipo()==UNIDAD&&normalizar(texto).equals(normalizar(unidad(c)));}
    public boolean usada(ConfiguracionOperativa c,boolean soloActivos){
        boolean producto=s.productos.findByEmpresaId(s.ctx.empresaId()).stream().filter(p->!soloActivos||p.isActivo()).anyMatch(p->c.getTipo()==CATEGORIA?referencia(c,p.getCategoriaRegistro(),p.getCategoria()):referencia(c,p.getUnidadVentaRegistro(),p.getUnidadVenta()));
        return producto||c.getTipo()==UNIDAD&&s.insumos.findByEmpresaId(s.ctx.empresaId()).stream().filter(i->!soloActivos||i.isActivo()).anyMatch(i->referencia(c,i.getUnidadMedidaRegistro(),i.getUnidadMedida()));
    }
    public void validarEdicion(ConfiguracionOperativa c,ConfigEntrada d){
        if(d.tipo()!=UNIDAD&&d.tipo()!=CATEGORIA)return;
        if(d.tipo()==UNIDAD){
            if(d.abreviatura()==null||d.abreviatura().isBlank()||d.clase()==null||!Set.of("masa","volumen","unidad").contains(normalizar(d.clase())))throw new NegocioException("La unidad requiere una abreviatura y una clase: masa, volumen o unidad");
            for(var otra:listar(UNIDAD))if(!Objects.equals(c.getId(),otra.getId())&&(normalizar(unidad(otra)).equals(normalizar(d.abreviatura()))||normalizar(otra.getNombre()).equals(normalizar(d.abreviatura()))||normalizar(unidad(otra)).equals(normalizar(d.nombre()))))throw new NegocioException("Ya existe una unidad con ese nombre o abreviatura en esta empresa");
            if(c.getId()!=null&&usada(c,false)&&(!normalizar(c.getAbreviatura()).equals(normalizar(d.abreviatura()))||!normalizar(c.getClase()).equals(normalizar(d.clase()))))throw new NegocioException("No cambie la abreviatura ni la clase de una unidad que ya está en uso; registre una nueva unidad");
        }
        if(c.getId()!=null&&!d.activo()&&c.getTipo()==UNIDAD&&s.listar(ConversionUnidad.class).stream().anyMatch(x->x.isActivo()&&(Objects.equals(x.getOrigen().getId(),c.getId())||Objects.equals(x.getDestino().getId(),c.getId()))))throw new NegocioException("Desactive primero las conversiones que utilizan esta unidad");
        if(c.getId()!=null&&!d.activo()&&usada(c,true))throw new NegocioException("El catálogo está en uso por artículos activos. Reasigne la categoría o desactive primero los artículos");
    }
    @Transactional public void actualizarNombres(ConfiguracionOperativa c){
        if(c.getTipo()!=CATEGORIA)return;
        s.productos.findByEmpresaId(s.ctx.empresaId()).stream().filter(p->p.getCategoriaRegistro()!=null&&Objects.equals(p.getCategoriaRegistro().getId(),c.getId())).forEach(p->p.setCategoria(c.getNombre()));
    }
}
