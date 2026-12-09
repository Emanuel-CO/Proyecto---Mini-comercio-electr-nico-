# Mercado Trust — Plataforma de Mini Comercio Electrónico

**Mercado Trust** es una plataforma full-stack de comercio electrónico diseñada para comercios locales en Colombia, con precios transparentes en pesos colombianos (**COP**), inventario en tiempo real y flujo de compra transaccional en 4 pasos.

---

## Funcionalidades principales

- **Autenticación y Seguridad (JWT + RBAC):** Registro de clientes (con validación de política de datos Ley 1581 de 2012), inicio de sesión con tokens JWT stateless, contraseñas cifradas con BCrypt, recuperación de contraseña con código de 6 dígitos y control de acceso por roles (`CLIENTE` y `ADMIN`).
- **Catálogo comercial:** Vitrina responsiva con búsqueda por nombre/SKU/categoría, filtros por categoría, ordenamiento por precio o nombre y etiquetas de estado de inventario (*En stock*, *Últimas unidades*, *Agotado*).
- **Carrito de compras (Regla del Cliente Limpio):** Cálculo de subtotales, verificación de stock en servidor y regla automática de **envío gratis** para compras desde `$ 150.000 COP` (tarifa fija local de `$ 12.000 COP` en pedidos menores).
- **Checkout en 4 pasos y comprobante digital:** Flujo guiado (Carrito -> Datos y Envío -> Método de Pago -> Confirmación) con descuento atómico de inventario en PostgreSQL, historial de pedidos (*Mis pedidos*), cancelación con restitución de stock y comprobante imprimible / exportable a PDF.
- **Panel de Administración (CRUD & KPIs):** Dashboard con métricas financieras en COP, alertas de bajo stock (`<= 5` unidades), gestión de estados de órdenes y CRUD completo de productos y categorías.

---

## Enlaces en Producción (Render)

| Servicio | URL |
|---|---|
| **Tienda (Frontend)** | [https://mercado-trust-frontend.onrender.com](https://mercado-trust-frontend.onrender.com) |
| **API (Backend)** | [https://mercado-trust-backend.onrender.com](https://mercado-trust-backend.onrender.com) |
| **Documentación Swagger** | [https://mercado-trust-backend.onrender.com/swagger-ui/index.html](https://mercado-trust-backend.onrender.com/swagger-ui/index.html) |

> **Nota sobre el plan gratuito de Render:** Los servicios gratuitos entran en reposo tras un periodo de inactividad, por lo que la primera petición puede tardar **~50 segundos** mientras despierta el servidor.

---

## Cuentas de Prueba (Demo)

Al iniciar la aplicación, `DataInitializer` y `DataSeeder` aprovisionan automáticamente las cuentas de demostración:

| Rol | Correo electrónico | Contraseña | Acceso |
|---|---|---|---|
| **Cliente** | `camila.rojas@correo.co` | `Cliente1234!` | Catálogo, carrito, checkout, historial y perfil |
| **Administrador** | `admin@mercadotrust.co` | `Admin1234!` | Tienda + Panel Admin (KPIs, órdenes, productos y categorías) |
| **Admin (respaldo `DataSeeder`)** | `admin@mercadotrust.com` | `Admin123*` | Creado automáticamente si no existe ningún `ADMIN` previo |

---

## Stack Tecnológico

- **Frontend:** React 19, TypeScript, Tailwind CSS v4, Vite 8, Lucide React
- **Backend:** Spring Boot 3.4 (Java 17), Spring Security (JWT / BCrypt / RBAC), Spring Data JPA, Springdoc OpenAPI (Swagger UI)
- **Base de Datos:** PostgreSQL 16
- **Infraestructura y Despliegue:** Docker, Docker Compose y Render (`render.yaml` + `backend/Dockerfile`)

---

## Ejecución en Local

### 1. Clonar el repositorio
```bash
git clone https://github.com/Emanuel-CO/Proyecto---Mini-comercio-electr-nico-.git
cd Proyecto---Mini-comercio-electr-nico-
```

### 2. Levantar PostgreSQL con Docker
```bash
docker compose up -d
```
*(Opcional: si es la primera vez y deseas cargar el esquema inicial manualmente, ejecuta `schema.sql` sobre el contenedor `mercado_trust_postgres`.)*

### 3. Iniciar el Backend (Spring Boot)
```bash
cd backend
mvn spring-boot:run
```
El backend quedará disponible en `http://localhost:8080` y Swagger UI en `http://localhost:8080/swagger-ui/index.html`.

### 4. Iniciar el Frontend (React + Vite)
En otra terminal desde la raíz del proyecto:
```bash
npm install
npm run dev
```
La aplicación web quedará disponible en `http://localhost:3000` (conectándose automáticamente a `http://localhost:8080` o a la URL configurada en `VITE_API_URL`).
