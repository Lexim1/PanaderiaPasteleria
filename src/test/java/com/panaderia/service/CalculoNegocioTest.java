package com.panaderia.service;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;
class CalculoNegocioTest {
 private BigDecimal n(String v){return new BigDecimal(v);}
 @Test void impuestoIncluidoNoCambiaPrecio(){var c=VentaService.calcular(n("118"),n("0"),n("18"),true);assertEquals(n("100.00"),c.base());assertEquals(n("18.00"),c.impuesto());assertEquals(n("118.00"),c.total());}
 @Test void impuestoSeparadoAplicaDescuentoAntesDeCalcular(){var c=VentaService.calcular(n("100"),n("10"),n("18"),false);assertEquals(n("90.00"),c.base());assertEquals(n("16.20"),c.impuesto());assertEquals(n("106.20"),c.total());}
 @Test void noImponeImpuestoFijo(){assertEquals(n("10.00"),VentaService.calcular(n("10"),n("0"),n("0"),false).total());assertEquals(n("10.50"),VentaService.calcular(n("10"),n("0"),n("5"),false).total());}
 @Test void rechazaDescuentoMayorAlSubtotal(){assertThrows(IllegalArgumentException.class,()->VentaService.calcular(n("10"),n("11"),n("0"),false));}
 @Test void consumoRedondeaHaciaArribaParaNoSubestimarInsumos(){assertEquals(n("0.334"),ProduccionService.consumo(n("1"),n("1"),n("3")));}
}
