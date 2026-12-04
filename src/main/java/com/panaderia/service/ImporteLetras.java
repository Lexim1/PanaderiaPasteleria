package com.panaderia.service;
import java.math.*;
import java.util.Locale;

public final class ImporteLetras {
    private ImporteLetras(){}
    private static final String[] UN={"CERO","UNO","DOS","TRES","CUATRO","CINCO","SEIS","SIETE","OCHO","NUEVE","DIEZ","ONCE","DOCE","TRECE","CATORCE","QUINCE","DIECISÉIS","DIECISIETE","DIECIOCHO","DIECINUEVE","VEINTE","VEINTIUNO","VEINTIDÓS","VEINTITRÉS","VEINTICUATRO","VEINTICINCO","VEINTISÉIS","VEINTISIETE","VEINTIOCHO","VEINTINUEVE"};
    private static final String[] DE={"","","","TREINTA","CUARENTA","CINCUENTA","SESENTA","SETENTA","OCHENTA","NOVENTA"},CE={"","CIENTO","DOSCIENTOS","TRESCIENTOS","CUATROCIENTOS","QUINIENTOS","SEISCIENTOS","SETECIENTOS","OCHOCIENTOS","NOVECIENTOS"};
    public static String soles(BigDecimal importe){
        var n=importe.setScale(2,RoundingMode.UNNECESSARY);long entero=n.setScale(0,RoundingMode.DOWN).longValueExact();
        return texto(n,entero);
    }
    private static String texto(BigDecimal n,long entero){
        if(n.signum()<0||entero>999_999_999_999L)throw new IllegalArgumentException("Importe fuera de rango");
        int centavos=n.remainder(BigDecimal.ONE).movePointRight(2).intValueExact();
        return apocopar(numero(entero))+" CON "+String.format(Locale.ROOT,"%02d",centavos)+"/100 "+(entero==1?"SOL":"SOLES");
    }
    private static String numero(long n){
        if(n<30)return UN[(int)n];
        if(n<100)return DE[(int)n/10]+(n%10==0?"":" Y "+numero(n%10));
        if(n==100)return "CIEN";
        if(n<1000)return CE[(int)n/100]+(n%100==0?"":" "+numero(n%100));
        if(n<1_000_000)return(n/1000==1?"MIL":apocopar(numero(n/1000))+" MIL")+(n%1000==0?"":" "+numero(n%1000));
        return(n/1_000_000==1?"UN MILLÓN":apocopar(numero(n/1_000_000))+" MILLONES")+(n%1_000_000==0?"":" "+numero(n%1_000_000));
    }
    private static String apocopar(String s){if(s.endsWith("VEINTIUNO"))return s.substring(0,s.length()-9)+"VEINTIÚN";if(s.endsWith("UNO"))return s.substring(0,s.length()-3)+"UN";return s;}
}
