package com.panaderia.service;

import com.panaderia.repository.NotificacionCorreoRepository;
import com.panaderia.domain.NotificacionCorreo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mail.javamail.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ServicioCorreoTest {
    @SuppressWarnings("unchecked") private ServicioCorreo servicio(JavaMailSender sender,String modo,NotificacionCorreoRepository repo){
        ObjectProvider<JavaMailSender> provider=mock(ObjectProvider.class);when(provider.getIfAvailable()).thenReturn(sender);
        var env=new MockEnvironment();env.setActiveProfiles("local");var s=new ServicioCorreo(repo,provider,env);
        ReflectionTestUtils.setField(s,"modo",modo);ReflectionTestUtils.setField(s,"remitente","sistema@example.test");ReflectionTestUtils.setField(s,"nombre","Plataforma de panaderías");return s;
    }
    @Test void modoSmtpNuncaExponeCodigos(){assertFalse(servicio(null,"SMTP",mock(NotificacionCorreoRepository.class)).permiteCodigoDemo(true));}
    @Test void simulacionExplicitaSinEnvioReal(){var repo=mock(NotificacionCorreoRepository.class);var s=servicio(null,"SIMULADO",repo);assertEquals(ServicioCorreo.Resultado.SIMULADO,s.enviar("cliente@example.test","Asunto","Secreto de prueba"));assertTrue(s.permiteCodigoDemo(true));var c=org.mockito.ArgumentCaptor.forClass(NotificacionCorreo.class);verify(repo).save(c.capture());assertEquals("SIMULADO",c.getValue().getEstado());}
    @Test void errorSmtpSeRegistraSinAfirmarEnvio(){var repo=mock(NotificacionCorreoRepository.class);var s=servicio(null,"SMTP",repo);assertEquals(ServicioCorreo.Resultado.FALLIDO,s.enviar("cliente@example.test","Asunto","Código"));var c=org.mockito.ArgumentCaptor.forClass(NotificacionCorreo.class);verify(repo).save(c.capture());assertEquals("FALLIDO",c.getValue().getEstado());}
    @Test void rechazaCabecerasInyectadas(){assertFalse(ServicioCorreo.direccionValida("a@example.test\r\nBcc:b@example.test"));assertFalse(ServicioCorreo.direccionValida("Nombre <a@example.test>"));assertTrue(ServicioCorreo.direccionValida("a@example.test"));}
    @Test void envioSmtpRealAUnReceptorLocal()throws Exception{
        try(var server=new ServerSocket(0,1,InetAddress.getLoopbackAddress())){
            server.setSoTimeout(5000);
            var recibido=CompletableFuture.supplyAsync(()->{
                try(var socket=server.accept();var reader=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));var writer=new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(),StandardCharsets.UTF_8))){
                    socket.setSoTimeout(5000);writer.write("220 prueba local\r\n");writer.flush();var contenido=new StringBuilder();boolean datos=false;String linea;
                    while((linea=reader.readLine())!=null){
                        if(datos){if(linea.equals(".")){datos=false;writer.write("250 recibido\r\n");}else{contenido.append(linea).append('\n');continue;}}
                        else if(linea.startsWith("DATA")){datos=true;writer.write("354 adelante\r\n");}
                        else if(linea.startsWith("QUIT")){writer.write("221 fin\r\n");writer.flush();break;}
                        else writer.write("250 OK\r\n");writer.flush();
                    }return contenido.toString();
                }catch(IOException e){throw new UncheckedIOException(e);}
            });
            var sender=new JavaMailSenderImpl();sender.setHost(server.getInetAddress().getHostAddress());sender.setPort(server.getLocalPort());sender.setDefaultEncoding("UTF-8");sender.getJavaMailProperties().put("mail.smtp.timeout","5000");sender.getJavaMailProperties().put("mail.smtp.connectiontimeout","5000");
            var s=servicio(sender,"SMTP",mock(NotificacionCorreoRepository.class));assertEquals(ServicioCorreo.Resultado.ACEPTADO_SMTP,s.enviar("cliente@example.test","Recuperación de contraseña","Código temporal: 123456"));
            String raw=recibido.get(6,TimeUnit.SECONDS);assertTrue(raw.contains("cliente@example.test"));assertTrue(raw.contains("123456"));
        }
    }
}
