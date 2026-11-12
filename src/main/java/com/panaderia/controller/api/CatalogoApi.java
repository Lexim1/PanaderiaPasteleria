package com.panaderia.controller.api;

import com.panaderia.service.CatalogoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping({"/api/gestion/catalogo-productos", "/gestion/api/catalogo-productos"})
@RequiredArgsConstructor
public class CatalogoApi {
    private final CatalogoService catalogo;

    @GetMapping public List<CatalogoService.Ficha> listar() { return catalogo.listar(); }

    @PutMapping("/{id}/ficha")
    public CatalogoService.Ficha editar(@PathVariable Long id, @Valid @RequestBody CatalogoService.DatosFicha d) {
        return catalogo.actualizar(id, d);
    }

    @PostMapping("/{id}/variantes") @ResponseStatus(HttpStatus.CREATED)
    public CatalogoService.Ficha variante(@PathVariable Long id, @Valid @RequestBody CatalogoService.Variante d) {
        return catalogo.variante(id, d);
    }

    @PostMapping(value="/{id}/imagen", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void imagen(@PathVariable Long id, @RequestParam MultipartFile archivo) throws IOException {
        catalogo.guardarImagen(id, archivo);
    }

    @GetMapping("/{id}/imagen")
    public ResponseEntity<byte[]> imagen(@PathVariable Long id) {
        var imagen = catalogo.imagen(id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(imagen.getTipoMime()))
                .cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff").body(imagen.getContenido());
    }
}
