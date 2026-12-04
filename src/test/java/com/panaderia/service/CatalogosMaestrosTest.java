package com.panaderia.service;
import com.panaderia.domain.*;
import com.panaderia.dto.OperacionDto.ConfigEntrada;
import com.panaderia.repository.*;
import com.panaderia.exception.NegocioException;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.panaderia.domain.ConfiguracionOperativa.Tipo.*;
class CatalogosMaestrosTest {
 final OperacionSoporte s=mock(OperacionSoporte.class);final ProductoRepository productos=mock(ProductoRepository.class);final InsumoRepository insumos=mock(InsumoRepository.class);final EmpresaContexto ctx=mock(EmpresaContexto.class);
 final CatalogosMaestrosService servicio=new CatalogosMaestrosService(s);ConfiguracionOperativa categoria,kg,g,litro;
 @BeforeEach void preparar(){ReflectionTestUtils.setField(s,"productos",productos);ReflectionTestUtils.setField(s,"insumos",insumos);ReflectionTestUtils.setField(s,"ctx",ctx);when(ctx.empresaId()).thenReturn(1L);categoria=c(1L,CATEGORIA,"Panadería",null,null);kg=c(2L,UNIDAD,"Kilogramo","kg","masa");g=c(3L,UNIDAD,"Gramo","g","masa");litro=c(4L,UNIDAD,"Litro","l","volumen");when(s.listar(ConfiguracionOperativa.class)).thenReturn(List.of(categoria,kg,g,litro));for(var c:List.of(categoria,kg,g,litro))when(s.obtener(ConfiguracionOperativa.class,c.getId())).thenReturn(c);}
 static ConfiguracionOperativa c(Long id,ConfiguracionOperativa.Tipo tipo,String nombre,String abrev,String clase){var c=new ConfiguracionOperativa();c.setId(id);c.setTipo(tipo);c.setNombre(nombre);c.setAbreviatura(abrev);c.setClase(clase);return c;}
 @Test void productoVinculaCategoriaYUnidadPorId(){var p=new Producto();servicio.producto(p,1L,null,2L,null);assertSame(categoria,p.getCategoriaRegistro());assertSame(kg,p.getUnidadVentaRegistro());assertEquals("kg",p.getUnidadVenta());}
 @Test void textoAnteriorSoloSeAceptaSiExisteEnCatalogo(){var p=new Producto();servicio.producto(p,null," panadería ",null,"KG");assertSame(kg,p.getUnidadVentaRegistro());assertThrows(NegocioException.class,()->servicio.producto(new Producto(),null,"Sin registrar",null,"kg"));}
 @Test void noAceptaIdDeOtraEmpresa(){when(s.obtener(ConfiguracionOperativa.class,99L)).thenThrow(NoSuchElementException.class);assertThrows(NoSuchElementException.class,()->servicio.producto(new Producto(),99L,null,2L,null));}
 @Test void noAceptaTipoConfundidoNiNombreContradictorio(){assertThrows(NegocioException.class,()->servicio.producto(new Producto(),2L,null,2L,null));assertThrows(NegocioException.class,()->servicio.producto(new Producto(),1L,"Tortas",2L,null));}
 @Test void noAceptaMaestroInactivoEnAlta(){kg.setActivo(false);assertThrows(NegocioException.class,()->servicio.producto(new Producto(),1L,null,2L,null));}
 @Test void permiteConservarUnidadInactivaEnEdicion(){kg.setActivo(false);var p=new Producto();p.setId(5L);p.setUnidadVentaRegistro(kg);p.setUnidadVenta("kg");servicio.producto(p,1L,null,2L,null);assertSame(kg,p.getUnidadVentaRegistro());}
 @Test void unidadBaseNoSePuedeCambiarNiEnProductoNiEnInsumo(){var p=new Producto();p.setId(5L);p.setUnidadVentaRegistro(kg);assertThrows(NegocioException.class,()->servicio.producto(p,1L,null,3L,null));var i=new Insumo();i.setId(5L);i.setUnidadMedidaRegistro(kg);assertThrows(NegocioException.class,()->servicio.insumo(i,3L,null));}
 @Test void aliasHistoricoSeVinculaSinCambiarSignificado(){var i=new Insumo();i.setId(5L);i.setUnidadMedida("Kilogramo");servicio.insumo(i,2L,null);assertSame(kg,i.getUnidadMedidaRegistro());}
 static ConfigEntrada entrada(String nombre,String abrev,String clase,boolean activo){return new ConfigEntrada(UNIDAD,nombre,abrev,clase,null,null,null,null,false,activo,null,null,null);}
 @Test void abreviaturasDuplicadasYClasesInvalidasSeRechazan(){assertThrows(NegocioException.class,()->servicio.validarEdicion(c(null,UNIDAD,"Otra",null,null),entrada("Otra","KG","masa",true)));assertThrows(NegocioException.class,()->servicio.validarEdicion(c(null,UNIDAD,"Otra",null,null),entrada("Otra","otra","inventada",true)));}
 @Test void noCambiaEscalaDeUnidadEnUso(){var p=new Producto();p.setUnidadVentaRegistro(kg);when(productos.findByEmpresaId(1L)).thenReturn(List.of(p));assertThrows(NegocioException.class,()->servicio.validarEdicion(kg,entrada("Kilogramo","kilos","masa",true)));}
 @Test void noDesactivaCatalogosUsadosPorArticulosActivos(){var p=new Producto();p.setCategoriaRegistro(categoria);when(productos.findByEmpresaId(1L)).thenReturn(List.of(p));var d=new ConfigEntrada(CATEGORIA,"Panadería",null,null,null,null,null,null,false,false,null,null,null);assertThrows(NegocioException.class,()->servicio.validarEdicion(categoria,d));}
 @Test void renombrarCategoriaActualizaArticulosVinculados(){var p=new Producto();p.setCategoriaRegistro(categoria);p.setCategoria("Antes");when(productos.findByEmpresaId(1L)).thenReturn(List.of(p));categoria.setNombre("Pan artesanal");servicio.actualizarNombres(categoria);assertEquals("Pan artesanal",p.getCategoria());}
}
