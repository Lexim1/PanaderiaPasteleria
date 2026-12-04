package com.panaderia.service;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.panaderia.dto.OperacionDto;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ContratoVentasJsonTest {
    private final ObjectMapper json=new ObjectMapper().findAndRegisterModules();
    @Test void cobroAnteriorSinCreditoSigueSiendoValido() throws Exception {
        var d=json.readValue("""
            {"carrito":{"sucursalId":1,"items":[{"productoId":2,"cantidad":1}],"descuento":0},
             "solicitudId":"00000000-0000-4000-8000-000000000001","medioId":3,"totalEsperado":10,"efectivoRecibido":10}
            """,PuntoVentaService.Cobro.class);
        assertFalse(Boolean.TRUE.equals(d.credito()));assertEquals(1,d.carrito().items().size());
    }
    @Test void ventaAnteriorSinCamposNuevosSigueSiendoValida() throws Exception {
        var d=json.readValue("""
            {"sucursalId":1,"items":[{"productoId":2,"cantidad":1}],"descuento":0,"pago":{"medioId":3,"monto":10}}
            """,OperacionDto.VentaEntrada.class);
        assertFalse(Boolean.TRUE.equals(d.credito()));assertNotNull(d.pago());
    }
    @Test void categoriaNoRequiereCamposDeOtrosTiposDeConfiguracion() throws Exception {
        var d=json.readValue("{\"tipo\":\"CATEGORIA\",\"nombre\":\"Panadería\",\"activo\":true}",OperacionDto.ConfigEntrada.class);
        assertEquals(com.panaderia.domain.ConfiguracionOperativa.Tipo.CATEGORIA,d.tipo());assertNull(d.requiereReferencia());
    }
}
