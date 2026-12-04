# Panadería y Pastelería — Backend

Backend multiempresarial con Java 17, Spring Boot, Spring Security, JPA y MySQL/MariaDB.
Incluye los controladores web y REST, reglas de negocio, persistencia y pruebas.

El frontend se mantiene en [PanaderiaPasteleria-frontend](https://github.com/Lexim1/PanaderiaPasteleria-frontend).
Es un módulo de recursos Thymeleaf; el backend lo incorpora como dependencia Maven
y genera un único JAR ejecutable. No es una SPA independiente ni requiere Node.

## Compilar los dos repositorios

Clonar ambos y compilar primero el frontend:

```powershell
git clone https://github.com/Lexim1/PanaderiaPasteleria-frontend.git
git clone https://github.com/Lexim1/PanaderiaPasteleria.git
cd PanaderiaPasteleria-frontend
.\mvnw.cmd install
cd ..\PanaderiaPasteleria
.\mvnw.cmd install
```

En Linux usar `./mvnw` en lugar de `mvnw.cmd`. En Spring Tools importar ambos como
proyectos Maven e instalar primero el frontend. El JAR final del backend está en
`target/PanaderiaPasteleria-0.0.1-SNAPSHOT.jar`; incluye las vistas y recursos web.

## Configurar y ejecutar

Definir DB_URL, DB_USER y DB_PASSWORD en el entorno del proceso. `.env.example`
es una referencia: Spring Boot no carga automáticamente archivos `.env`.
Para una instalación nueva configurar APP_SUPERADMIN_PASSWORD y APP_JWT_SECRET.
No activar el perfil local en producción: contiene cuentas de demostración.

```bash
java -jar target/PanaderiaPasteleria-0.0.1-SNAPSHOT.jar
```

Para MariaDB en cPanel añadir:
`--spring.jpa.database-platform=org.hibernate.dialect.MariaDBDialect`.
El puerto predeterminado es 2450. El arranque actualiza el esquema de forma aditiva;
conservar una copia de seguridad antes de actualizar una instalación existente.

Autenticación REST: POST `/api/auth/token`; panel web: `/login`.
La API se documenta en `/swagger-ui.html` cuando está habilitada.
Las contraseñas del personal se administran desde Personal por el ADMIN de su empresa.
Las categorías y unidades se administran por empresa y se seleccionan por ID.

## Alcance y pendientes

Los comprobantes locales no equivalen a una aceptación tributaria de SUNAT.
La emisión oficial requiere los accesos y certificado/proveedor correspondientes.
El correo real requiere SMTP configurado y permitido por el servidor.
No se incluyen contraseñas reales, bases de datos, respaldos, tokens o evidencias privadas.
