# StorePro POS

Sistema de **punto de venta (POS) de escritorio** para bodegas y minimarkets, desarrollado en **Java + JavaFX** con base de datos **MySQL**. Gestiona inventario, ventas con control de stock en tiempo real, compras a proveedores, historial y anulación de ventas, y administración de empleados con control de acceso por roles.

![Dashboard](docs/screenshots/dashboard.png)

---

## Características

| Módulo | Qué hace |
|---|---|
| **Panel principal** | Ventas de hoy frente a ayer; rendimiento con selector de periodo (**7 días**, **este mes** por día, **6 meses** por mes) con lo vendido, la **ganancia neta estimada** (venta − costo histórico de lo vendido), las **compras a proveedores** y el **Top 5** de productos; estado del inventario, alertas de stock y últimas ventas. |
| **Inventario** | Catálogo con búsqueda en tiempo real y resaltado de stock bajo o agotado. |
| **Caja** | Carrito de venta, búsqueda o registro de clientes por DNI, validación de stock acumulado y cobro transaccional. |
| **Compras** | Órdenes a proveedor, consulta de **qué proveedores venden cada producto** con su precio referencial, y alta rápida de proveedores. |
| **Proveedores** | CRUD de proveedores (RUC de 11 dígitos), su catálogo de productos con precio referencial y la consulta inversa «¿quién vende este producto?». |
| **Clientes** | CRUD de clientes con DNI (8) o RUC (11); «Público General» protegido y clientes con ventas no eliminables. |
| **Reportes** | **Historial de ventas** con filtros combinables (rango de fechas, cliente / documento / N° y estado Activas / Anuladas), detalle de productos y anulación transaccional; **Cierre de caja** diario o mensual (total vendido, tickets, ticket promedio, anuladas, compras, ganancia bruta estimada y desglose por cajero). |
| **Mantenimiento** | Productos (alta, edición y baja con confirmación) y categorías (crear, renombrar y eliminar sin duplicados). |
| **Empleados** | CRUD de usuarios con protección de cuentas críticas. |

### Seguridad y robustez
- **Contraseñas con hash PBKDF2-HMAC-SHA256** y sal aleatoria. Las contraseñas en texto plano heredadas se migran automáticamente en el siguiente login.
- **Credenciales fuera del código**: se leen de `config.properties`, que está en `.gitignore`.
- **Control de roles en dos capas**: en la interfaz (menú lateral) y en los servicios (`SesionUsuario.requerirAdmin()`).
- **Cuentas protegidas**: no se puede eliminar ni degradar al Administrador principal (`id = 1`) (servicio, UI y triggers), solo él puede cambiar su usuario o contraseña, y nadie elimina la propia cuenta con sesión activa.
- **Integridad de datos**: restricciones `CHECK` en MySQL (precios > 0, stock ≥ 0, DNI/RUC/teléfono con formato), validaciones en los procedimientos almacenados y `TextFormatter` en la UI.
- **Transacciones ACID** en ventas, compras y anulaciones. El descuento de stock es atómico (`UPDATE … WHERE stock >= ?`): dos cajas no pueden vender el mismo stock.
- **Ventas inmutables**: una venta no se borra, se **anula** (estado, fecha y usuario) y su stock vuelve en la misma transacción; dos anulaciones simultáneas no devuelven el stock dos veces. Triggers impiden borrar ventas o modificar una anulada.
- **Ganancia con costo histórico**: cada línea de venta guarda el precio de compra del momento (`detalle_ventas.costo_unitario`), así los reportes no cambian si luego se edita el costo del producto.
- **Sin fugas JDBC**: todas las conexiones y sentencias se cierran con `try-with-resources`.
- **Bloqueo de intentos en el servicio**: 3 fallos de login o de PIN de recuperación bloquean el acceso (30 s, luego el doble, con tope); reabrir la pantalla no lo reinicia. El tiempo de respuesta no revela qué usuarios existen.
- **Sin inyecciones**: SQL 100 % parametrizado, boleta HTML con escape estricto y CSV con fórmulas neutralizadas. Las alertas nunca muestran SQL ni stacktraces.

---

## Stack tecnológico

| Capa | Tecnología |
|---|---|
| Lenguaje | Java 25 (Temurin) |
| UI | JavaFX 26 (FXML + CSS) |
| Base de datos | MySQL 8.0.16+ / 9.x |
| Acceso a datos | JDBC (`mysql-connector-j` 9.x), procedimientos almacenados |
| IDE | IntelliJ IDEA |

---

## Arquitectura

Arquitectura en capas con dependencias en un solo sentido:

```
┌──────────────────────────────────────────────────────────┐
│  Vista (FXML + CSS)          src/resources/fxml, css     │
├──────────────────────────────────────────────────────────┤
│  Controller (JavaFX)         com.storepro.controller     │  solo eventos de UI
├──────────────────────────────────────────────────────────┤
│  Service (reglas de negocio) com.storepro.service        │  validaciones, roles, totales
├──────────────────────────────────────────────────────────┤
│  DAO (JDBC)                  com.storepro.dao            │  SQL, transacciones, SPs
├──────────────────────────────────────────────────────────┤
│  MySQL                       database/storepro.sql       │  CHECKs, FKs, SPs, vistas
└──────────────────────────────────────────────────────────┘
       Model (POJOs) com.storepro.model · Utilidades com.storepro.util
```

```
StorePro/
├── config.properties.example   # Plantilla de configuración (copiar a config.properties)
├── scripts/                    # empaquetar-mac.sh (.dmg) y empaquetar-windows.ps1/.bat (.exe/.msi)
├── .github/workflows/          # build-installers.yml: genera ambos instaladores (manual)
├── database/
│   └── storepro.sql            # Script maestro: tablas, SPs, vista y datos de prueba
├── docs/screenshots/
└── src/
    ├── com/storepro/
    │   ├── App.java / MainLauncher.java
    │   ├── controller/         # Login, Menu (sidebar), Inicio, Inventario, Caja, Compras, ...
    │   ├── service/            # UsuarioService, VentaService, CompraService, ...
    │   ├── dao/                # Conexion, ProductoDAO, VentaDAO, CompraDAO, ProveedorProductoDAO, ...
    │   ├── model/              # Producto, Venta, DetalleVenta, Usuario, ProveedorProducto, ...
    │   └── util/               # AlertaUtil, ValidadorUI, SesionUsuario, PasswordUtil, VistaUtil, ...
    └── resources/              # ← marcar como "Resources Root"
        ├── fxml/
        └── css/storepro.css
```

### Modelo de datos

`categorias` · `productos` · `usuarios` · `clientes` · `proveedores` · **`proveedor_producto`** (N:M con `precio_referencial`) · `ventas` / `detalle_ventas` · `compras` / `detalle_compras`

Procedimientos: `sp_actualizar_producto`, `sp_agregar_stock`. Vista: `vw_proveedores_por_producto`.

---

## Instalación y ejecución

### Requisitos
- JDK 21 o superior (el proyecto está configurado con Temurin 25)
- [JavaFX SDK](https://gluonhq.com/products/javafx/) 21 o superior
- [MySQL Server](https://dev.mysql.com/downloads/mysql/) 8.0.16 o superior
- [MySQL Connector/J](https://dev.mysql.com/downloads/connector/j/)
- IntelliJ IDEA

### 1. Base de datos

> ⚠️ El script **recrea** las tablas de `storepro_db`: borra los datos existentes.

```bash
mysql -u root -p < database/storepro.sql
```

También puedes abrir `database/storepro.sql` en MySQL Workbench y ejecutarlo completo (⚡).

### 2. Configuración

```bash
cp config.properties.example config.properties
```

Edita `config.properties` con tus credenciales de MySQL (guárdalo en UTF-8). Si el archivo no existe, la app usa `localhost:3306`, usuario `root` y contraseña vacía, e indica en consola cómo corregirlo si la conexión falla.

La app instalada (`.dmg` / `.exe`) busca el archivo en la carpeta del usuario: `~/Library/Application Support/StorePro/` en macOS y `%APPDATA%\StorePro\` en Windows (también acepta `-Dstorepro.config=/ruta/config.properties`). Los instaladores se generan con los scripts de `scripts/`: ver la sección 5 de [GUIA.md](GUIA.md).

| Clave | Descripción |
|---|---|
| `db.url` | URL JDBC de `storepro_db` |
| `db.user` / `db.password` | Credenciales de MySQL |
| `app.recovery.pin` | PIN para "¿Olvidaste tu contraseña?" (vacío = recuperación deshabilitada) |
| `app.stock.minimo` | Umbral de alerta de stock bajo (por defecto 10) |

### 3. IntelliJ IDEA
1. **File → Open** y elige la carpeta del proyecto.
2. **File → Project Structure → Libraries → +**: agrega los `.jar` de `javafx-sdk/lib` y `mysql-connector-j-x.x.x.jar`.
3. **Project Structure → Modules → Sources**: `src` debe estar como *Sources* y `src/resources` como *Resources*. Si no lo está, clic derecho sobre `src/resources` → **Mark Directory as → Resources Root**.
4. Ejecuta **`com.storepro.MainLauncher`** (clic derecho → *Run 'MainLauncher.main()'*).
   `MainLauncher` existe para poder ejecutar JavaFX desde el classpath sin configurar módulos.

> Si aparece *"JavaFX runtime components are missing"*, ejecuta `MainLauncher` en lugar de `App`, o agrega en *VM options*:
> `--module-path /ruta/javafx-sdk/lib --add-modules javafx.controls,javafx.fxml`

---

## Credenciales de prueba

| Usuario | Contraseña | Rol | Acceso |
|---|---|---|---|
| `admin` | `admin123` | Administrador | Todos los módulos |
| `frank` | `venta123` | Cajero | Inventario y Caja |

Cliente genérico: **Público General** (se usa cuando no se ingresa DNI). Ejemplos de DNI registrados: `45879632`, `70123456`.

---

## Capturas

| Login | Caja |
|---|---|
| ![Login](docs/screenshots/login.png) | ![Caja](docs/screenshots/caja.png) |

| Compras (proveedores por producto) | Mantenimiento e historial |
|---|---|
| ![Compras](docs/screenshots/compras.png) | ![Mantenimiento](docs/screenshots/mantenimiento.png) |

| Empleados | Vista del Cajero (acceso restringido) |
|---|---|
| ![Empleados](docs/screenshots/empleados.png) | ![Cajero](docs/screenshots/cajero.png) |

---

## Reglas de negocio principales

- Cantidades, precio de venta y precio de costo deben ser **> 0**. El stock nunca puede ser **< 0**.
- Una venta no puede superar el stock disponible, contando lo que ya está en el carrito.
- En Compras, el producto debe existir en la BD antes de agregarse. Cada compra actualiza el precio referencial del proveedor.
- Anular una venta devuelve el stock en la misma transacción; la venta queda como «Anulada» y no suma en reportes.
- DNI: 8 dígitos · RUC: 11 dígitos · Teléfono: 9 dígitos (opcional). Un cliente puede tener DNI o RUC.
- Categorías únicas sin distinguir mayúsculas, tildes ni espacios; una categoría con productos no se elimina.
- Productos, clientes y proveedores con historial (ventas o compras) no se eliminan. «Público General» no se modifica ni se elimina (también lo impiden triggers en MySQL).
