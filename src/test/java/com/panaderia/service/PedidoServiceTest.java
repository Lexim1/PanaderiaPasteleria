package com.panaderia.service;

import com.panaderia.domain.*;
import com.panaderia.dto.PedidoDto;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.PedidoRepository;
import org.junit.jupiter.api.*;
import org.mockito.*;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PedidoServiceTest {
    @Mock PedidoRepository pedidos;
    @Mock EmpresaContexto ctx;
    @Mock OperacionSoporte operaciones;
    @Mock ExistenciasService existencias;
    @Mock NotificacionesPedidoService notificaciones;
    PedidoService servicio;
    AutoCloseable mocks;

    @BeforeEach void setup() {
        mocks = MockitoAnnotations.openMocks(this);
        servicio = new PedidoService(pedidos, ctx, operaciones, existencias,notificaciones);
    }

    @AfterEach void cerrarMocks() throws Exception { mocks.close(); }

    @Test void stockInsuficienteNoGuardaPedido() {
        var usuario = new Usuario();
        usuario.setRol(Usuario.Rol.CAJERO);
        var producto = new Producto();
        producto.setId(7L);
        producto.setNombre("Pan");
        producto.setPrecio(BigDecimal.ONE);
        producto.setStock(1);
        when(ctx.usuario()).thenReturn(usuario);
        when(operaciones.producto(7L)).thenReturn(producto);
        doThrow(new NegocioException("Stock insuficiente")).when(operaciones)
                .stockProducto(eq(producto), isNull(), eq(-2), isNull(), eq(MovimientoExistencia.Tipo.RESERVA), anyString(), anyString());
        var dto = new PedidoDto("Ana", null, Pedido.Modalidad.LOCAL, null, List.of(new PedidoDto.Item(7L, 2)));
        assertThrows(NegocioException.class, () -> servicio.crear(dto));
        verify(pedidos, never()).save(any());
    }

    @Test void transicionPendienteAEntregadoEsInvalida() {
        var pedido = new Pedido();
        when(ctx.empresaId()).thenReturn(1L);
        when(pedidos.bloquear(2L, 1L)).thenReturn(Optional.of(pedido));
        when(pedidos.buscarDetalle(2L, 1L)).thenReturn(Optional.of(pedido));
        assertThrows(NegocioException.class, () -> servicio.cambiarEstado(2L, Pedido.Estado.ENTREGADO));
    }

    @Test void pedidoDeOtraEmpresaEsInaccesible() {
        when(ctx.empresaId()).thenReturn(1L);
        when(pedidos.buscarDetalle(99L, 1L)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> servicio.obtener(99L));
        verify(pedidos).buscarDetalle(99L, 1L);
    }
}
