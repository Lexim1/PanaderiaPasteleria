# Panadería y Pastelería

## Requisitos y ejecución
- Java 17 y Maven (incluye `mvnw`).
- Inicie MySQL en XAMPP. Por defecto se conecta a `localhost:3306`, usuario `root`, contraseña vacía; la URL crea `panaderia_db` y Hibernate actualiza el esquema. Ajuste `src/main/resources/application.properties` si usa otra configuración.
- Ejecute `./mvnw spring-boot:run` (Windows: `mvnw.cmd spring-boot:run`).

## Accesos de demostración
- Empresa 1: `admin1/admin123`, `cajero1/cajero1123`.
- Empresa 2: `admin2/admin123`, `cajero2/cajero2123`.

## URLs
- Panel: http://localhost:8080/login
- Swagger: http://localhost:8080/swagger-ui.html
- API: `/api/productos`, `/api/pedidos`, `/api/auth/me`. Swagger usa la sesión del navegador. Inicie sesión en `/login` y abra Swagger en ese mismo navegador. CSRF permanece activo.

## Módulos del panel
- **Productos:** ADMIN crea, edita y activa/desactiva; CAJERO consulta activos.
- **Inventario:** ADMIN crea/edita insumos, registra entradas, salidas y ajustes con motivo, y consulta historial; CAJERO consulta existencias. Los insumos bajo mínimo se resaltan.
- **Pedidos:** CAJERO y ADMIN crean pedidos con varios productos; el sistema calcula el total y descuenta stock. El detalle permite avanzar por los estados válidos. Solo ADMIN puede cancelar y reponer stock.
- **Dashboard:** muestra contadores y pedidos/ventas.

## Verificación manual
1. Inicie sesión y revise `/dashboard`, `/productos`, `/insumos` y `/pedidos`.
2. Como ADMIN cree y edite un producto y un insumo; intente guardar un nombre vacío para comprobar validación.
3. En Inventario registre una entrada/salida y revise el historial.
4. Cree un pedido con varios productos y avance sus estados; confirme que cambie el stock.
5. Reinicie la aplicación y compruebe que los registros persisten en MySQL.

## Supuestos y alcance
- Los datos de demostración se insertan una sola vez al encontrar vacía la tabla de empresas; no se sobrescriben datos existentes. El inicializador carga usuarios y productos; insumos y pedidos se crean desde el panel.
- Los usuarios son globalmente únicos para facilitar el login.
- Bootstrap y Bootstrap Icons se cargan desde CDN.
- El proyecto conserva la versión Spring Boot 4.1.2 del pom existente, aunque el requerimiento original mencionaba Boot 3.x.
- Las listas web están implementadas, pero la paginación y los filtros por texto/fecha/estado aún no están incorporados.
