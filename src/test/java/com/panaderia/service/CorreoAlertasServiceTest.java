package com.panaderia.service;
import com.panaderia.domain.*;
import com.panaderia.repository.NotificacionPedidoRepository;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CorreoAlertasServiceTest {
    final NotificacionPedidoRepository repo=mock(NotificacionPedidoRepository.class);
    final ServicioCorreo correo=mock(ServicioCorreo.class);
    final ModulosService modulos=mock(ModulosService.class);
    final CorreoAlertasService servicio=new CorreoAlertasService(repo,correo,modulos);
    NotificacionPedido aviso(){var e=new Empresa();e.setId(10L);e.setRazonSocial("Empresa de prueba");e.setNombreComercial("Panadería");var n=new NotificacionPedido();n.setEmpresa(e);n.setContacto("cliente@example.test");n.setMensaje("Pedido listo");n.setCorreoEstado("PENDIENTE");n.setCorreoProximoIntento(LocalDateTime.now().minusSeconds(1));when(repo.bloquear(1L)).thenReturn(Optional.of(n));when(modulos.habilitado(10L,Modulo.PEDIDOS)).thenReturn(true);return n;}
    @Test void falloSeReintentaSinMarcarEnviado(){var n=aviso();when(correo.enviar(anyString(),anyString(),anyString())).thenReturn(ServicioCorreo.Resultado.FALLIDO);servicio.procesar(1L);assertEquals("PENDIENTE",n.getCorreoEstado());assertEquals(1,n.getCorreoIntentos());assertTrue(n.getCorreoProximoIntento().isAfter(LocalDateTime.now()));assertNull(n.getCorreoAceptadoEn());}
    @Test void cincoFallosDetienenReintentos(){var n=aviso();n.setCorreoIntentos(4);when(correo.enviar(anyString(),anyString(),anyString())).thenReturn(ServicioCorreo.Resultado.FALLIDO);servicio.procesar(1L);assertEquals("FALLIDO",n.getCorreoEstado());}
    @Test void aceptadoNoSeEnviaPorSegundaVez(){var n=aviso();when(correo.enviar(anyString(),anyString(),anyString())).thenReturn(ServicioCorreo.Resultado.ACEPTADO_SMTP);servicio.procesar(1L);servicio.procesar(1L);assertEquals("ACEPTADO_SMTP",n.getCorreoEstado());verify(correo,times(1)).enviar(anyString(),anyString(),anyString());}
    @Test void empresaInactivaNoEnviaAviso(){var n=aviso();n.getEmpresa().setEstado(false);servicio.procesar(1L);assertEquals("CANCELADO",n.getCorreoEstado());verifyNoInteractions(correo);}
}
