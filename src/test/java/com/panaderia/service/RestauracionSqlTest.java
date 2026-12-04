package com.panaderia.service;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class RestauracionSqlTest {
    @Test void conservaPuntosYComillasDentroDeLosDatos()throws Exception{
        var sentencias=new ArrayList<String>();
        RestauracionService.ejecutar(new BufferedReader(new StringReader("-- cabecera\nSET NAMES utf8mb4;\nCREATE TABLE `t` (`v` varchar(200));\nINSERT INTO `t` VALUES ('Pan; torta \\'especial\\'');\n-- FIN DEL RESPALDO\n")),sentencias::add);
        assertEquals(3,sentencias.size());assertTrue(sentencias.get(2).contains("Pan; torta"));
    }
    @Test void rechazaCambiosDeBaseYSqlAjenoAlFormato(){assertThrows(IOException.class,()->RestauracionService.ejecutar(new BufferedReader(new StringReader("USE panaderia_db;")),s->fail("No debe ejecutarse")));}
    @Test void rechazaUnRespaldoTruncado(){assertThrows(IOException.class,()->RestauracionService.ejecutar(new BufferedReader(new StringReader("INSERT INTO `t` VALUES ('incompleto")),s->{}));}
}
