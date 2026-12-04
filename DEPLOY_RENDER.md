# Guía de Despliegue en Render — Mercado Trust

El repositorio incluye un Blueprint (`render.yaml`) configurado para desplegar los 3 componentes automáticamente:

1. **Base de datos (`mercado-trust-db`)**: PostgreSQL administrado en Render.
2. **Backend (`mercado-trust-backend`)**: Contenedor Docker (`backend/Dockerfile`) con Maven 3.9.9 + Eclipse Temurin 17.
3. **Frontend (`mercado-trust-frontend`)**: Sitio estático Vite/React compilado en `dist/`.

---

## Pasos para desplegar en Render

1. Ingresa a [https://dashboard.render.com](https://dashboard.render.com).
2. Haz clic en **New +** -> **Blueprint**.
3. Conecta tu repositorio de GitHub (`Emanuel-CO/Proyecto---Mini-comercio-electr-nico-`) y selecciona la rama `dev` (o `main`).
4. Render detectará automáticamente el archivo `render.yaml` y creará la base de datos, el backend y el frontend.
5. Haz clic en **Apply** para iniciar el despliegue.

---

## Notas importantes post-despliegue

- **Tablas y usuarios demo:** Al arrancar por primera vez con `JPA_DDL_AUTO=update`, Hibernate crea las tablas automáticamente y `DataInitializer` registra las cuentas demo:
  - **Admin:** `admin@mercadotrust.co` / `Admin1234!`
  - **Cliente:** `camila.rojas@correo.co` / `Cliente1234!`
- **URLs en producción:** Si Render asigna un subdominio distinto (por ejemplo `mercado-trust-backend-xxxx.onrender.com`), actualiza:
  - En `mercado-trust-frontend` -> Environment: `VITE_API_URL` con la URL pública del backend y vuelve a ejecutar **Manual Deploy**.
  - En `mercado-trust-backend` -> Environment: `CORS_ALLOWED_ORIGINS` con la URL pública del frontend.
- **Datos semilla de categorías/productos:** Si deseas cargar las categorías y productos iniciales en la base de datos de Render, puedes ejecutar los `INSERT` de `schema.sql` (sección 8) desde la consola **PSQL** de `mercado-trust-db` en Render.
