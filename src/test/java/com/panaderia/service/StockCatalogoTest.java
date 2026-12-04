package com.panaderia.service;
import com.panaderia.domain.*;
import com.panaderia.dto.*;
import com.panaderia.repository.*;
import com.panaderia.exception.NegocioException;
import org.junit.jupiter.api.*;
import java.util.*;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class StockCatalogoTest {
 final ProductoRepository productos=mock(ProductoRepository.class);final InsumoRepository insumos=mock(InsumoRepository.class);final EmpresaContexto ctx=mock(EmpresaContexto.class);final OperacionSoporte s=mock(OperacionSoporte.class);final CatalogosMaestrosService catalogos=mock(CatalogosMaestrosService.class);
 final ProductoService ps=new ProductoService(productos,ctx,s,catalogos);final InsumoService is=new InsumoService(insumos,mock(MovimientoInsumoRepository.class),ctx,s,catalogos);
 @BeforeEach void preparar(){var e=new Empresa();e.setId(1L);var u=new Usuario();u.setEmpresa(e);u.setUsername("admin");when(ctx.usuario()).thenReturn(u);when(ctx.empresaId()).thenReturn(1L);}
 @Test void apiNoSilenciaStockInicialEnProducto(){var d=new ProductoApiEntrada("PAN","Pan",null,null,BigDecimal.ONE,true,1L,2L,10,null);assertThrows(NegocioException.class,()->ps.guardarApi(d,null));verify(productos,never()).save(any());}
 @Test void formularioNoAdmiteAltaConStockSinMovimiento(){var d=new ProductoDto(null,"PAN","Pan",null,null,BigDecimal.ONE,10,true,1L,2L,null);assertThrows(NegocioException.class,()->ps.guardar(d,null));verify(productos,never()).save(any());}
 @Test void putPuedeConservarElStockActualSinModificarlo(){var p=new Producto();p.setId(8L);p.setPrecio(BigDecimal.ONE);p.setStock(10);when(productos.bloquear(8L,1L)).thenReturn(Optional.of(p));var d=new ProductoApiEntrada("PAN","Pan",null,null,BigDecimal.ONE,true,1L,2L,10,null);assertSame(p,ps.guardarApi(d,8L));assertEquals(10,p.getStock());}
 @Test void putNoPermiteAlterarStock(){var p=new Producto();p.setId(8L);p.setStock(10);when(productos.bloquear(8L,1L)).thenReturn(Optional.of(p));var d=new ProductoApiEntrada("PAN","Pan",null,null,BigDecimal.ONE,true,1L,2L,11,null);assertThrows(NegocioException.class,()->ps.guardarApi(d,8L));assertEquals(10,p.getStock());}
 @Test void insumoNoNaceConStockSinEntrada(){var d=new InsumoApiEntrada("HAR","Harina",null,BigDecimal.TEN,BigDecimal.ZERO,true,2L);assertThrows(NegocioException.class,()->is.guardarApi(d,null));verify(insumos,never()).save(any());}
 @Test void edicionDeInsumoNoIgnoraCambioDeStock(){var i=new Insumo();i.setId(3L);i.setStockActual(BigDecimal.TEN);when(insumos.bloquear(3L,1L)).thenReturn(Optional.of(i));var d=new InsumoApiEntrada("HAR","Harina",null,BigDecimal.ONE,BigDecimal.ZERO,true,2L);assertThrows(NegocioException.class,()->is.guardarApi(d,3L));assertEquals(BigDecimal.TEN,i.getStockActual());}
}
