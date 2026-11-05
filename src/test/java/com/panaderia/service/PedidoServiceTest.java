package com.panaderia.service;
import com.panaderia.domain.*;import com.panaderia.dto.PedidoDto;import com.panaderia.exception.NegocioException;import com.panaderia.repository.*;import org.junit.jupiter.api.*;import org.mockito.*;import java.util.*;import java.math.*;import static org.junit.jupiter.api.Assertions.*;import static org.mockito.Mockito.*;
class PedidoServiceTest {
 @Mock PedidoRepository pedidos; @Mock ProductoRepository productos; @Mock EmpresaContexto ctx; PedidoService servicio;
 @BeforeEach void setup(){MockitoAnnotations.openMocks(this);servicio=new PedidoService(pedidos,productos,ctx);}
 @Test void stockInsuficienteNoGuardaPedido(){Empresa e=new Empresa();Usuario u=new Usuario();Producto p=new Producto();p.setNombre("Pan");p.setStock(1);when(ctx.empresaId()).thenReturn(1L);when(ctx.usuario()).thenReturn(u);when(productos.findByIdAndEmpresaId(7L,1L)).thenReturn(Optional.of(p));when(productos.descontarStock(7L,1L,2)).thenReturn(0);var dto=new PedidoDto("Ana",null,Pedido.Modalidad.LOCAL,null,List.of(new PedidoDto.Item(7L,2)));assertThrows(NegocioException.class,()->servicio.crear(dto));verify(pedidos,never()).save(any());}
 @Test void transicionPendienteAEntregadoEsInvalida(){Pedido p=new Pedido();p.setEstado(Pedido.Estado.PENDIENTE);when(ctx.empresaId()).thenReturn(1L);when(pedidos.buscarDetalle(2L,1L)).thenReturn(Optional.of(p));assertThrows(NegocioException.class,()->servicio.cambiarEstado(2L,Pedido.Estado.ENTREGADO));}
 @Test void pedidoDeOtraEmpresaEsInaccesible(){when(ctx.empresaId()).thenReturn(1L);when(pedidos.buscarDetalle(99L,1L)).thenReturn(Optional.empty());assertThrows(NoSuchElementException.class,()->servicio.obtener(99L));verify(pedidos).buscarDetalle(99L,1L);}
}
