package com.panaderia.repository;

import com.panaderia.domain.ImagenProducto;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ImagenProductoRepository extends JpaRepository<ImagenProducto, Long> {
    Optional<ImagenProducto> findByEmpresaIdAndProductoId(Long empresa, Long producto);

    @Query("select i.producto.id from ImagenProducto i where i.empresa.id = :empresa")
    List<Long> productosConImagen(Long empresa);
}
