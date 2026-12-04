package com.panaderia.controller.web;

import com.panaderia.service.DocumentoComprobanteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.NoSuchElementException;

@Controller @RequiredArgsConstructor
public class DocumentoComprobanteWeb {
    private final DocumentoComprobanteService documentos;
    @GetMapping("/comprobantes/{id}/imprimir") public String imprimir(@PathVariable Long id,Model m){
        try{var d=documentos.obtener(id);m.addAttribute("documento",d);m.addAttribute("importeLetras",com.panaderia.service.ImporteLetras.soles(d.total()));m.addAttribute("tipoDocumento",d.clienteDocumento()!=null&&d.clienteDocumento().matches("\\d{8}")?"DNI":d.clienteDocumento()!=null&&d.clienteDocumento().matches("\\d{11}")?"RUC":"Documento");return "comprobante";}
        catch(NoSuchElementException e){throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Comprobante no encontrado");}
    }
}
