package com.panaderia.service;

import com.panaderia.domain.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class IgvNotificacionesVerificacionTest {
    final OperacionSoporte soporte=mock(OperacionSoporte.class);
    final PoliticaService politicas=new PoliticaService(soporte);
    final VentaService ventas=new VentaService(soporte,null,null,politicas,null);
    BigDecimal n(String s){return new BigDecimal(s);}
    ConfiguracionTributaria tributo(String tasa,boolean incluido){var t=new ConfiguracionTributaria();t.setPorcentaje(n(tasa));t.setIncluido(incluido);t.setVigenteDesde(LocalDateTime.now().minusDays(1));return t;}
    @Test void ceroPorCientoNoAgregaImpuesto(){
        for(boolean incluido:new boolean[]{true,false}){
            var c=ventas.calcularConfigurado(n("100"),n("10"),tributo("0",incluido));
            assertEquals(n("90.00"),c.total());assertEquals(n("90.00"),c.base());assertEquals(n("0.00"),c.impuesto());
        }
    }
    @Test void dieciochoIncluidoConservaTotal(){
        var c=ventas.calcularConfigurado(n("118"),n("0"),tributo("18",true));
        assertEquals(n("100.00"),c.base());assertEquals(n("18.00"),c.impuesto());assertEquals(n("118.00"),c.total());
    }
    @Test void dieciochoAdicionalSeCalculaDespuesDelDescuento(){
        var c=ventas.calcularConfigurado(n("100"),n("10"),tributo("18",false));
        assertEquals(n("90.00"),c.base());assertEquals(n("16.20"),c.impuesto());assertEquals(n("106.20"),c.total());
    }
    @Test void configuracionFuturaNoCambiaVentasActuales(){
        var actual=tributo("18",true);var futura=tributo("0",true);futura.setVigenteDesde(LocalDateTime.now().plusDays(1));
        when(soporte.listar(ConfiguracionTributaria.class)).thenReturn(List.of(futura,actual));
        assertSame(actual,ventas.tributoVigente());
    }
    @Test void avisoConContactoSeRegistraEnPanelSinAfirmarEnvio(){
        var politica=new PoliticaNegocio();politica.setNotificarPedidos(true);
        when(soporte.listar(PoliticaNegocio.class)).thenReturn(List.of(politica));
        var p=new Pedido();p.setId(10L);p.setNombreCliente("Cliente de prueba");p.setContacto("cliente@example.test");
        new NotificacionesPedidoService(soporte,politicas).cambio(p,"LISTO");
        var captor=ArgumentCaptor.forClass(NotificacionPedido.class);verify(soporte).nuevo(captor.capture());
        assertEquals("PANEL",captor.getValue().getCanal());assertEquals("REGISTRADA",captor.getValue().getEstado());assertTrue(captor.getValue().getMensaje().contains("LISTO"));
    }
    @Test void avisoDeshabilitadoOContactoVacioNoGeneraRegistro(){
        var politica=new PoliticaNegocio();politica.setNotificarPedidos(false);
        when(soporte.listar(PoliticaNegocio.class)).thenReturn(List.of(politica));
        var servicio=new NotificacionesPedidoService(soporte,politicas);var p=new Pedido();p.setContacto("cliente@example.test");servicio.cambio(p,"LISTO");
        politica.setNotificarPedidos(true);p.setContacto(" ");servicio.cambio(p,"LISTO");
        verify(soporte,never()).nuevo(any(NotificacionPedido.class));
    }
}
