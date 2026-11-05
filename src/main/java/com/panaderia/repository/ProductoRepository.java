package com.panaderia.repository;
import com.panaderia.domain.Producto;import java.util.*;import org.springframework.data.domain.*;import org.springframework.data.jpa.repository.*;import org.springframework.data.repository.query.Param;
public interface ProductoRepository extends JpaRepository<Producto,Long>{
 List<Producto> findByEmpresaId(Long empresaId);Optional<Producto> findByIdAndEmpresaId(Long id,Long empresaId);boolean existsByEmpresaIdAndCodigoIgnoreCase(Long empresaId,String codigo);boolean existsByEmpresaIdAndCodigoIgnoreCaseAndIdNot(Long empresaId,String codigo,Long id);
 @Query("select p from Producto p where p.empresa.id=:empresa and (:q is null or lower(p.nombre) like lower(concat('%',:q,'%')) or lower(p.codigo) like lower(concat('%',:q,'%'))) and (:activo is null or p.activo=:activo)") Page<Producto> buscar(@Param("empresa") Long empresa,@Param("q") String q,@Param("activo") Boolean activo,Pageable pageable);
 @Modifying(flushAutomatically=true) @Query(value="UPDATE producto SET stock=stock-:cantidad WHERE id=:id AND empresa_id=:empresa AND activo=1 AND stock>=:cantidad",nativeQuery=true) int descontarStock(@Param("id") Long id,@Param("empresa") Long empresa,@Param("cantidad") int cantidad);
 @Modifying(flushAutomatically=true) @Query(value="UPDATE producto SET stock=stock+:cantidad WHERE id=:id AND empresa_id=:empresa",nativeQuery=true) int devolverStock(@Param("id") Long id,@Param("empresa") Long empresa,@Param("cantidad") int cantidad);
}
