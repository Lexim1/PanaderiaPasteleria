package com.panaderia.service;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import java.io.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Representación interna en papel térmico de 80 mm. No acredita aceptación SUNAT. */
public final class ComprobantePdf {
 private ComprobantePdf(){}
 public static byte[] generar(DocumentoComprobanteService.Documento d){
  try(var out=new ByteArrayOutputStream();var pdf=new PDDocument();var p=new Pagina(pdf)){
   p.centro(Objects.toString(d.nombreComercial(),d.emisorNombre()),14,true);
   p.centro(d.emisorNombre(),8,false);p.centro("RUC / identificador: "+d.emisorRuc(),8,true);
   p.centro(d.direccion(),8,false);p.centro(d.sucursal(),8,false);p.raya();
   p.centro(d.tipo()+" DE VENTA",11,true);p.centro("REGISTRO INTERNO",8,true);p.centro(d.numero(),10,true);p.raya();
   p.texto("Fecha: "+d.fecha().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))+"   Hora: "+d.fecha().format(DateTimeFormatter.ofPattern("HH:mm:ss")),8,false);
   p.texto("CLIENTE: "+d.clienteNombre(),8,false);
   String doc=Objects.toString(d.clienteDocumento(),"");
   p.texto((doc.matches("\\d{8}")?"DNI: ":doc.matches("\\d{11}")?"RUC: ":"DOCUMENTO: ")+(doc.isBlank()?"SIN DOCUMENTO":doc),10,true);
   if(d.clienteDireccion()!=null)p.texto(d.clienteDireccion(),8,false);
   if(!"EMITIDO_LOCAL".equals(d.estado()))p.centro(d.estado(),10,true);
   if(d.motivoAnulacion()!=null)p.texto("Motivo: "+d.motivoAnulacion(),8,true);
   p.raya();p.fila("Descripción","Cant.","P. unit.","P. total",true);p.raya();
   for(var l:d.lineas())p.producto(l.codigo()+" - "+l.descripcion(),String.valueOf(l.cantidad()),m(l.precioUnitario()),m(l.importe()));
   p.raya();p.total("Subtotal",d.subtotal(),false);p.total("Descuento",d.descuento(),false);
   p.total("Base imponible",d.baseImponible(),false);p.total("IGV / impuesto",d.impuesto(),false);p.total("TOTAL S/",d.total(),true);p.raya();
   p.texto("SON: "+ImporteLetras.soles(d.total()),8,true);p.raya();
   p.centro("Venta #"+d.ventaId()+" - "+d.usuario(),7,false);p.centro(d.aviso(),7,true);
   if(d.huella()!=null){p.centro("Integridad local SHA-256 (no es firma digital)",6,false);p.centro(d.huella(),6,false);}
   p.centro("Gracias por su compra",9,true);
   p.close();pdf.save(out);return out.toByteArray();
  }catch(IOException e){throw new IllegalStateException("No se pudo generar el PDF del comprobante",e);}
 }
 private static String m(BigDecimal n){return n.setScale(2).toPlainString();}
 private static final class Pagina implements AutoCloseable {
  static final float W=226.77f,H=1000,M=10;
  final PDDocument pdf;final PDFont regular=new PDType1Font(Standard14Fonts.FontName.HELVETICA),bold=new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
  PDPageContentStream stream;PDPage page;float y;
  Pagina(PDDocument pdf)throws IOException{this.pdf=pdf;nueva();}
  void nueva()throws IOException{close();page=new PDPage(new PDRectangle(W,H));pdf.addPage(page);stream=new PDPageContentStream(pdf,page);y=H-22;}
  List<String> dividir(String raw,PDFont font,int size,float width)throws IOException{
   String s=limpio(Objects.toString(raw,""),font);var partes=new ArrayList<String>();var linea=new StringBuilder();
   for(String palabra:s.split("\\s+")){
    if(ancho(linea+" "+palabra,font,size)>width&&linea.length()>0){partes.add(linea.toString().strip());linea.setLength(0);}
    for(char ch:palabra.toCharArray()){if(ancho(linea.toString()+ch,font,size)>width){partes.add(linea.toString().strip());linea.setLength(0);}linea.append(ch);}linea.append(' ');
   }
   partes.add(linea.toString().strip());return partes;
  }
  float ancho(String s,PDFont f,int size)throws IOException{return f.getStringWidth(s)/1000*size;}
  void escribir(String t,float x,int size,PDFont f)throws IOException{stream.beginText();stream.setFont(f,size);stream.newLineAtOffset(x,y);stream.showText(limpio(t,f));stream.endText();}
  void espacio(float n)throws IOException{if(y<30+n)nueva();}
  void centro(String s,int size,boolean fuerte)throws IOException{var f=fuerte?bold:regular;for(String l:dividir(s,f,size,W-2*M)){espacio(size+4);escribir(l,(W-ancho(l,f,size))/2,size,f);y-=size+4;}}
  void texto(String s,int size,boolean fuerte)throws IOException{var f=fuerte?bold:regular;for(String l:dividir(s,f,size,W-2*M)){espacio(size+4);escribir(l,M,size,f);y-=size+4;}}
  void raya()throws IOException{espacio(8);y-=3;stream.setLineWidth(.5f);stream.moveTo(M,y);stream.lineTo(W-M,y);stream.stroke();y-=9;}
  void fila(String a,String b,String c,String d,boolean fuerte)throws IOException{espacio(12);var f=fuerte?bold:regular;escribir(a,M,7,f);escribir(b,113-ancho(b,f,7),7,f);escribir(c,162-ancho(c,f,7),7,f);escribir(d,W-M-ancho(d,f,7),7,f);y-=12;}
  void producto(String desc,String cantidad,String precio,String total)throws IOException{var partes=dividir(desc,regular,7,83);for(int i=0;i<partes.size();i++)fila(partes.get(i),i==0?cantidad:"",i==0?precio:"",i==0?total:"",false);}
  void total(String label,BigDecimal n,boolean fuerte)throws IOException{espacio(14);var f=fuerte?bold:regular;int size=fuerte?10:8;escribir(label,M,size,f);String valor=m(n);escribir(valor,W-M-ancho(valor,f,size),size,f);y-=size+5;}
  String limpio(String s,PDFont f){var b=new StringBuilder();s.codePoints().forEach(cp->{String ch=new String(Character.toChars(cp));if(Character.isISOControl(cp)){b.append(' ');return;}try{f.encode(ch);b.append(ch);}catch(Exception e){b.append('?');}});return b.toString();}
  public void close()throws IOException{if(stream!=null){stream.close();stream=null;float bottom=Math.max(0,y-12);var rect=new PDRectangle(0,bottom,W,H-bottom);page.setMediaBox(rect);page.setCropBox(rect);}}
 }
}

