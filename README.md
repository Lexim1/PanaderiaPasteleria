# Panadería y pastelería

Sistema de gestión para panaderías con Java 17, Spring Boot, MySQL y Thymeleaf. Incluye compras y recepciones, inventario por almacén y lote, recetas y producción, ventas, caja, clientes, pedidos y comprobantes internos. La plataforma administra empresas y cada empresa gestiona sus usuarios y operaciones.

## Ejecutar en local

Crea el esquema vacío con `CREATE DATABASE IF NOT EXISTS panaderia_db CHARACTER SET utf8mb4;` si vas a instalarlo por primera vez. Ejecuta el script de inicio desde PowerShell en la carpeta del proyecto.

```powershell
.\iniciar.ps1
```

El script solicita la contraseña de MySQL y arranca el servicio en [localhost:2450](http://localhost:2450/login). Para ejecutar desde tu IDE, configura `DB_URL`, `DB_USER` y `DB_PASSWORD`. Usa `.env.example` como referencia. VS Code puede cargar las variables desde el archivo local `.env`.

En una instalación nueva, la aplicación crea las tablas y la cuenta `superadmin`. Puedes fijar una contraseña inicial de al menos 10 caracteres con `APP_SUPERADMIN_PASSWORD`. Si la dejas vacía, la aplicación genera una clave temporal y la muestra al iniciar. La opción `APP_DEMO_DATA=true` activa los datos de demostración.

## Operación y pruebas

- Registra una empresa desde `/superadmin`. Desde el panel de la empresa, configura sucursal, almacenes, turno, medio de pago e impuesto vigente.
- Registra un proveedor y un insumo. Crea una compra, ordénala y recibe la mercancía. Puedes recibir por partes y registrar el lote y vencimiento del insumo.
- Crea el producto, la receta y el plan de producción. El panadero registra el consumo, la producción conforme y las mermas desde Taller.
- Abre caja, registra la venta en el punto de venta y consulta su ticket. Puedes cerrar la caja y revisar los movimientos de inventario.
- Importa las colecciones de `postman/`. Configura `baseUrl` y las credenciales de la aplicación en el entorno. La API usa HTTP Basic y las vistas usan sesión.
- Ejecuta `.\mvnw.cmd test` con `DB_URL`, `DB_USER` y `DB_PASSWORD` configuradas para una base de pruebas. Las pruebas de integración de `pruebas/` crean registros y se deben ejecutar sobre un esquema de pruebas.

Consulta el [flujo de operación](docs/VIDEO-Y-REQUERIMIENTOS.md), la [matriz de requerimientos](docs/MATRIZ-REQUERIMIENTOS.md) y las [consultas de integridad](pruebas/VERIFICAR-OPERACION-VIDEO.sql). Las ventas al crédito, promociones y facturación electrónica figuran entre los requerimientos pendientes.
