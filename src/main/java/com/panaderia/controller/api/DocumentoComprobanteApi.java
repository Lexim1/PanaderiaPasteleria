package com.panaderia.controller.api;

import com.panaderia.dto.OperacionDto.ComprobanteEntrada;
import com.panaderia.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController @RequiredArgsConstructor @RequestMapping({"/api/gestion/comprobantes","/gestion/api/comprobantes"})
public class DocumentoComprobanteApi {
    private final ComprobanteService emitir;
    private final DocumentoComprobanteService documentos;
    @PostMapping("/boleta") public DocumentoComprobanteService.Documento boleta(@Valid @RequestBody ComprobanteEntrada d){return documentos.obtener(emitir.boleta(d).getId());}
    @GetMapping("/{id}/detalle") public DocumentoComprobanteService.Documento detalle(@PathVariable Long id){return documentos.obtener(id);}
    @GetMapping("/{id}/verificar") public DocumentoComprobanteService.Documento verificar(@PathVariable Long id){return documentos.obtener(id);}
    @GetMapping(value="/{id}/pdf",produces=MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> pdf(@PathVariable Long id){
        var d=documentos.obtener(id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"comprobante-"+id+".pdf\"").body(ComprobantePdf.generar(d));
    }
}
