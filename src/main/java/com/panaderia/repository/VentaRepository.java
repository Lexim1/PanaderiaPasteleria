package com.panaderia.repository;

import com.panaderia.domain.Venta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VentaRepository extends JpaRepository<Venta, Long> {
    Optional<Venta> findByEmpresaIdAndSolicitudPos(Long empresa, String solicitud);
    List<Venta> findTop50ByEmpresaIdOrderByIdDesc(Long empresa);
    List<Venta> findTop50ByEmpresaIdAndUsuarioOrderByIdDesc(Long empresa, String usuario);

    interface Dia {
        java.time.LocalDate getFecha();
        long getOperaciones();
        java.math.BigDecimal getIngresos();
    }

    @Query(value="""
            SELECT DATE(creado) AS fecha, COUNT(*) AS operaciones, SUM(total) AS ingresos
            FROM venta WHERE empresa_id=:empresa AND estado='CONFIRMADA'
              AND creado>=:desde AND creado<:hasta AND (:usuario IS NULL OR usuario=:usuario)
            GROUP BY DATE(creado) ORDER BY DATE(creado)
            """, nativeQuery=true)
    List<Dia> actividad(Long empresa, String usuario, LocalDateTime desde, LocalDateTime hasta);

    interface CantidadProducto {
        Long getProductoId();
        Long getCantidad();
    }

    @Query("""
            select d.producto.id as productoId, sum(d.cantidad) as cantidad from DetalleVenta d
            where d.empresa.id = :empresa and d.venta.sucursal.id = :sucursal and d.venta.estado = :estado
              and d.venta.creado >= :desde and d.venta.creado < :hasta
            group by d.producto.id
            """)
    List<CantidadProducto> demanda(Long empresa, Long sucursal, Venta.Estado estado, LocalDateTime desde, LocalDateTime hasta);

    @Query(value="""
            SELECT COUNT(DISTINCT DATE(creado)) FROM venta WHERE empresa_id=:empresa AND sucursal_id=:sucursal
              AND estado='CONFIRMADA' AND creado>=:desde AND creado<:hasta
            """, nativeQuery=true)
    long diasConVenta(Long empresa, Long sucursal, LocalDateTime desde, LocalDateTime hasta);
}
