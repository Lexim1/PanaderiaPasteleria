package com.panaderia.service;

import com.panaderia.domain.ConfiguracionOperativa;
import com.panaderia.domain.ImagenProducto;
import com.panaderia.domain.Producto;
import com.panaderia.dto.ProductoApiEntrada;
import com.panaderia.exception.NegocioException;
import com.panaderia.repository.ImagenProductoRepository;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.*;

import static com.panaderia.domain.Usuario.Rol.*;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class CatalogoService {
    private static final long MAX_BYTES = 900_000;
    private final OperacionSoporte s;
    private final ProductoService productos;
    private final ImagenProductoRepository imagenes;

    public record Ficha(Long id, String codigo, String nombre, String etiqueta, String categoria, Long categoriaId,
                        String unidadVenta, Long unidadVentaId, String descripcion, String alergenos, String presentacion, Long padreId,
                        BigDecimal precio, int stock, Integer stockMinimo, boolean activo, Long imagenId,
                        Producto.Tipo tipo, Integer vidaUtilDias, boolean controlaLote) {}
    public record DatosFicha(Long categoriaId, @Size(max=1000) String descripcion, @Size(max=255) String alergenos,
                            @PositiveOrZero Integer stockMinimo) {}
    public record Variante(@NotBlank @Size(max=80) String codigo, @NotBlank @Size(max=60) String presentacion,
                           @Size(max=100) String unidadVenta, Long unidadVentaId,
                           @NotNull @DecimalMin("0.01") @Digits(integer=10,fraction=2) BigDecimal precio) {}

    public List<Ficha> listar() {
        s.permiso(CAJERO, PANADERO, PRODUCCION, ALMACEN, COMPRADOR);
        var fotos = new HashSet<>(imagenes.productosConImagen(s.ctx.empresaId()));
        return productos.listar().stream().sorted(Comparator.comparing(Producto::etiqueta, String.CASE_INSENSITIVE_ORDER))
                .map(p -> vista(p, fotos)).toList();
    }

    private Ficha vista(Producto p, Set<Long> fotos) {
        var padre = p.getProductoPadre();
        Long padreId = padre == null ? null : padre.getId();
        Long foto = fotos.contains(p.getId()) ? p.getId() : fotos.contains(padreId) ? padreId : null;
        var categoria = p.getCategoriaRegistro();
        return new Ficha(p.getId(), p.getCodigo(), p.getNombre(), p.etiqueta(),
                categoria == null ? p.getCategoria() : categoria.getNombre(), categoria == null ? null : categoria.getId(),
                p.getUnidadVenta(),p.getUnidadVentaRegistro()==null?null:p.getUnidadVentaRegistro().getId(), p.getDescripcion(), p.getAlergenos(), p.getPresentacion(), padreId,
                p.getPrecio(), p.getStock(), p.getStockMinimo(), p.isActivo(), foto,
                p.getTipo(), p.getVidaUtilDias(), p.isControlaLote());
    }

    @Transactional
    public Ficha actualizar(Long id, DatosFicha d) {
        s.iniciar();
        var producto = s.producto(id);
        if (d.categoriaId() != null) {
            var categoria = s.configuracion(d.categoriaId(), ConfiguracionOperativa.Tipo.CATEGORIA);
            producto.setCategoriaRegistro(categoria);
            producto.setCategoria(categoria.getNombre());
        } else if(producto.getCategoriaRegistro()==null)throw new NegocioException("Seleccione una categoría registrada por el administrador");
        producto.setDescripcion(d.descripcion());
        producto.setAlergenos(d.alergenos());
        producto.setStockMinimo(d.stockMinimo());
        s.auditar("PRODUCTOS", "EDITAR_FICHA", id, "Datos de catálogo actualizados");
        return vista(producto, new HashSet<>(imagenes.productosConImagen(s.ctx.empresaId())));
    }

    @Transactional
    public Ficha variante(Long padreId, Variante d) {
        s.iniciar();
        var padre = s.producto(padreId);
        if (!padre.isActivo() || padre.getProductoPadre() != null)
            throw new NegocioException("Seleccione un producto base activo");
        if (s.productos.findByEmpresaId(s.ctx.empresaId()).stream().anyMatch(p ->
                p.getProductoPadre() != null && p.getProductoPadre().getId().equals(padreId)
                        && d.presentacion().trim().equalsIgnoreCase(p.getPresentacion())))
            throw new NegocioException("Esa presentación ya está registrada para este producto");
        var producto = productos.guardarApi(new ProductoApiEntrada(d.codigo().trim(), padre.getNombre(),
                padre.getCategoriaRegistro()==null?padre.getCategoria():null, d.unidadVenta(), d.precio(), true, padre.getCategoriaRegistro()==null?null:padre.getCategoriaRegistro().getId(), d.unidadVentaId(),null,null), null);
        producto.setProductoPadre(padre);
        producto.setPresentacion(d.presentacion().trim());
        producto.setCategoriaRegistro(padre.getCategoriaRegistro());
        producto.setTipo(padre.getTipo());
        producto.setVidaUtilDias(padre.getVidaUtilDias());
        producto.setAlergenos(padre.getAlergenos());
        s.auditar("PRODUCTOS", "CREAR_PRESENTACION", producto.getId(), "Producto base #" + padreId);
        return vista(producto, new HashSet<>(imagenes.productosConImagen(s.ctx.empresaId())));
    }

    public ImagenProducto imagen(Long id) {
        s.permiso(CAJERO, PANADERO, PRODUCCION, ALMACEN, COMPRADOR);
        return imagenes.findByEmpresaIdAndProductoId(s.ctx.empresaId(), id)
                .orElseThrow(() -> new NoSuchElementException("Imagen no encontrada"));
    }

    @Transactional(rollbackFor=IOException.class)
    public void guardarImagen(Long id, MultipartFile archivo) throws IOException {
        s.iniciar();
        var producto = s.producto(id);
        if (archivo.isEmpty() || archivo.getSize() > MAX_BYTES)
            throw new IllegalArgumentException("Seleccione una imagen JPEG o PNG de hasta 900 KB");
        String mime = validarImagen(archivo);
        var imagen = imagenes.findByEmpresaIdAndProductoId(s.ctx.empresaId(), id).orElseGet(ImagenProducto::new);
        imagen.setEmpresa(producto.getEmpresa());
        imagen.setProducto(producto);
        imagen.setTipoMime(mime);
        imagen.setContenido(archivo.getBytes());
        imagenes.save(imagen);
        s.auditar("PRODUCTOS", "IMAGEN", id, "Imagen de catálogo actualizada");
    }

    private static String validarImagen(MultipartFile archivo) throws IOException {
        try (var datos = new MemoryCacheImageInputStream(archivo.getInputStream())) {
            var readers = ImageIO.getImageReaders(datos);
            if (!readers.hasNext()) throw new IllegalArgumentException("La imagen no es válida");
            var reader = readers.next();
            try {
                reader.setInput(datos, true, true);
                String formato = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!formato.equals("jpeg") && !formato.equals("png"))
                    throw new IllegalArgumentException("Solo se admiten imágenes JPEG y PNG");
                if ((long)reader.getWidth(0) * reader.getHeight(0) > 8_000_000)
                    throw new IllegalArgumentException("La imagen excede los 8 megapíxeles");
                reader.read(0);
                return "image/" + formato;
            } finally {
                reader.dispose();
            }
        } catch (javax.imageio.IIOException e) {
            throw new IllegalArgumentException("No se pudo leer la imagen");
        }
    }
}
