# StorePro POS

Sistema de **punto de venta (POS) de escritorio** para bodegas y minimarkets, desarrollado en **Java 25 + JavaFX 26** con base de datos **MySQL**. Gestiona inventario, ventas con control de stock en tiempo real, compras a proveedores, clientes, historial y anulación de ventas, cierre de caja, boletas imprimibles y exportación a Excel, con control de acceso por roles. Se distribuye con instaladores nativos para **macOS (`.dmg`)** y **Windows (`.exe` / `.msi`)**.

**Versión 1.0.0**

![Panel principal](docs/screenshots/dashboard.png)

---

## Características

| Módulo | Qué hace |
|---|---|
| **Acceso** | Login *split-screen* con la marca de StorePro, bloqueo progresivo tras 3 intentos fallidos y recuperación de contraseña con PIN. |
| **Panel principal** | Ventas de hoy frente a ayer; rendimiento con selector de periodo (**7 días**, **este mes** por día, **6 meses** por mes) con lo vendido, la **ganancia neta estimada** (venta − costo histórico de lo vendido), las **compras a proveedores** y el **Top 5** de productos; estado del inventario, alertas de stock y últimas ventas. |
| **Inventario** | Catálogo con búsqueda en tiempo real, filtros por categoría, resaltado de stock bajo o agotado y **exportación CSV** (sin el precio de costo). |
| **Caja** | Buscador por código de barras o nombre (F2), carrito con validación de stock acumulado, cliente por DNI, **cobro en capa modal** (F9) con efectivo recibido y vuelto, y **boleta** imprimible o guardada como HTML. |
| **Compras** | Órdenes a proveedor, consulta de **qué proveedores venden cada producto** con su precio referencial, y alta rápida de proveedores. |
| **Proveedores** | CRUD de proveedores (RUC de 11 dígitos), su catálogo de productos con precio referencial y la consulta inversa «¿quién vende este producto?». |
| **Clientes** | CRUD de clientes con DNI (8) o RUC (11); «Público General» protegido y clientes con ventas no eliminables. |
| **Reportes** | **Historial de ventas** con filtros combinables (rango de fechas, cliente / documento / N° y estado Activas / Anuladas), detalle, reimpresión de boleta, anulación transaccional y exportación CSV; **Cierre de caja** diario o mensual (total vendido, tickets, ticket promedio, anuladas, compras, ganancia bruta estimada, desglose por cajero y más vendidos) exportable a CSV. |
| **Mantenimiento** | Productos (alta, edición con margen en vivo y baja con confirmación) y categorías (crear, renombrar y eliminar sin duplicados). |
| **Empleados** | CRUD de usuarios con roles Administrador / Cajero y protección de cuentas críticas. |

### Diseño
- **Tema azul eléctrico** con **modo Claro y Oscuro** que se cambia en tiempo real desde el menú lateral (*Apariencia*) y se recuerda entre sesiones. Todos los colores son *tokens* `-sp-*` de `storepro.css`; la especificación completa está en [DESIGN.md](DESIGN.md).
- Íconos SVG lineales propios (sin emojis), ícono oficial en la ventana, el `.dmg` y el `.exe`/`.msi`.
- Buscador rápido con **⌘K** (macOS) o **Ctrl K** (Windows); en pantalla completa de macOS ningún diálogo salta a otro escritorio.

### Boletas y exportación
- **Boleta de 72 mm** (rollo de 80 mm) para ticketeras con driver del sistema, o cualquier impresora A4/carta. Sin impresora, se guarda como **HTML** con botón *Imprimir* (y se puede pasar a PDF desde el navegador). Los datos del negocio salen de `config.properties`.
- **Exportación CSV** de Inventario, Historial de ventas y Cierre de caja: UTF-8 con BOM, separador según la región (o `csv.separador`), montos numéricos, fechas ISO, DNI y códigos como texto y fórmulas neutralizadas.

### Seguridad y robustez
- **Contraseñas con hash PBKDF2-HMAC-SHA256** y sal aleatoria. Las contraseñas en texto plano heredadas se migran automáticamente en el siguiente login.
- **Credenciales fuera del código**: se leen de `config.properties`, que está en `.gitignore` y nunca entra a los instaladores.
- **Control de roles en dos capas**: en la interfaz (menú lateral) y en los servicios (`SesionUsuario.requerirAdmin()`). Un cajero solo reimprime las boletas que él cobró.
- **Cuentas protegidas**: no se puede eliminar ni degradar al Administrador principal (`id = 1`) (servicio, UI y triggers), solo él puede cambiar su usuario o contraseña, y nadie elimina la propia cuenta con sesión activa.
- **«Cero no es un precio»**: precio de venta, precio de costo, precio referencial y cantidades deben ser **> 0** (y el stock **≥ 0**) en los 3 niveles: `TextFormatter` en la UI, `Validacion.esPrecioValido` en los servicios (rechaza también NaN, infinito y montos que redondean a S/ 0.00) y `CHECK` / procedimientos almacenados en MySQL.
- **Transacciones ACID** en ventas, compras y anulaciones. El descuento de stock es atómico (`UPDATE … WHERE stock >= ?`): dos cajas no pueden vender el mismo stock.
- **Ventas inmutables**: una venta no se borra, se **anula** (estado, fecha y usuario) y su stock vuelve en la misma transacción; dos anulaciones simultáneas no devuelven el stock dos veces. Triggers impiden borrar ventas o modificar una anulada.
- **Ganancia con costo histórico**: cada línea de venta guarda el precio de compra del momento (`detalle_ventas.costo_unitario`), así los reportes no cambian si luego se edita el costo del producto.
- **Sin fugas JDBC**: todas las conexiones y sentencias se cierran con `try-with-resources`.
- **Bloqueo de intentos en el servicio**: 3 fallos de login o de PIN de recuperación bloquean el acceso (30 s, luego el doble, con tope); reabrir la pantalla no lo reinicia. El tiempo de respuesta no revela qué usuarios existen.
- **Sin inyecciones**: SQL 100 % parametrizado, boleta HTML con escape estricto y CSV con fórmulas neutralizadas. Las alertas nunca muestran SQL ni stacktraces.
- **Auditoría de seguridad: 253 pruebas superadas** sobre una base de datos aislada: XSS en la boleta, inyección CSV y SQL, contraseñas, entradas extremas, bloqueo de intentos, control de acceso por rol, registros protegidos por triggers, concurrencia (dos cajas, dos administradores), rollback completo de transacciones, compatibilidad Windows/macOS e higiene de conexiones. La batería vive en `test/` y se ejecuta con `scripts/ejecutar-pruebas.sh` (ver [Pruebas de seguridad](#pruebas-de-seguridad)).

---

## Stack tecnológico

| Capa | Tecnología |
|---|---|
| Lenguaje | Java 25 (Temurin) |
| UI | JavaFX 26 (FXML + CSS), tema Claro / Oscuro |
| Base de datos | MySQL 8.0.16+ / 9.x |
| Acceso a datos | JDBC (`mysql-connector-j` 9.x), `PreparedStatement`, procedimientos almacenados y triggers |
| Empaquetado | `jpackage` (JDK 25) + JavaFX jmods → `.dmg`, `.exe`, `.msi` |
| IDE | IntelliJ IDEA (sin Maven/Gradle) |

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
│  MySQL                       database/storepro.sql       │  CHECKs, FKs, SPs, triggers, vista
└──────────────────────────────────────────────────────────┘
       Model (POJOs) com.storepro.model · Utilidades com.storepro.util
```

El mapa detallado de qué concepto de POO y de base de datos vive en cada archivo, y cómo se construyó el sistema paso a paso, está en la sección 6 de [GUIA.md](GUIA.md).

```
StorePro/
├── config.properties.example   # Plantilla de configuración (copiar a config.properties)
├── scripts/                    # empaquetar-mac.sh (.dmg), empaquetar-windows.ps1/.bat (.exe/.msi) y ejecutar-pruebas.sh
├── .github/workflows/          # build-installers.yml: genera ambos instaladores (manual)
├── database/
│   └── storepro.sql            # Script maestro: tablas, SPs, triggers, vista y datos de prueba
├── docs/screenshots/           # Capturas del README
├── test/                       # Batería de 253 pruebas de seguridad (mismos paquetes que src/)
└── src/
    ├── com/storepro/
    │   ├── App.java / MainLauncher.java
    │   ├── controller/         # Login, Menu (sidebar), Inicio, Inventario, Caja, Compras, Reportes, Tema, ...
    │   ├── service/            # UsuarioService, VentaService, CompraService, ReporteService, ...
    │   ├── dao/                # Conexion, ProductoDAO, VentaDAO, CompraDAO, ReporteDAO, ...
    │   ├── model/              # Persona, Cliente, Producto, Venta, DetalleVenta, Usuario, ...
    │   └── util/               # AlertaUtil, ValidadorUI, Validacion, PasswordUtil, TicketUtil, CsvUtil, ...
    └── resources/              # ← marcar como "Resources Root"
        ├── fxml/
        ├── css/storepro.css
        └── images/             # storepro-icon.png (ventana), storepro.icns (macOS), storepro.ico (Windows)
```

### Modelo de datos

`categorias` · `productos` · `usuarios` · `clientes` · `proveedores` · **`proveedor_producto`** (N:M con `precio_referencial`) · `ventas` / `detalle_ventas` (con `estado` y `costo_unitario`) · `compras` / `detalle_compras`

Procedimientos: `sp_actualizar_producto`, `sp_agregar_stock`. Vista: `vw_proveedores_por_producto`. Triggers: `trg_clientes_proteger_*`, `trg_usuarios_proteger_principal_*`, `trg_ventas_proteger_*`.

---

## Instalación y ejecución

### Opción A: instaladores (bodega)

Descargue `StorePro POS-1.0.0.dmg` (macOS) o `StorePro POS-1.0.0.exe` / `.msi` (Windows). La app lleva su propio Java y JavaFX: **no hace falta instalar Java**. Solo necesita MySQL con la base creada (paso «1. Base de datos» de la opción B). La instalación, la configuración y cómo generar los instaladores están en la sección 5 de [GUIA.md](GUIA.md).

### Opción B: desde el código (desarrollo)

#### Requisitos
- JDK 25 (Temurin)
- [JavaFX SDK](https://gluonhq.com/products/javafx/) 26
- [MySQL Server](https://dev.mysql.com/downloads/mysql/) 8.0.16 o superior
- [MySQL Connector/J](https://dev.mysql.com/downloads/connector/j/) 9.x
- IntelliJ IDEA

#### 1. Base de datos

> ⚠️ El script **recrea** las tablas de `storepro_db`: borra los datos existentes.

```bash
mysql -u root -p < database/storepro.sql
```

También puede abrir `database/storepro.sql` en MySQL Workbench y ejecutarlo completo (⚡). Incluye ~6 meses de ventas y compras de prueba con fechas relativas al día actual.

#### 2. Configuración

```bash
cp config.properties.example config.properties
```

Edite `config.properties` con sus credenciales de MySQL (guárdelo en UTF-8). Si el archivo no existe, la app usa `localhost:3306`, usuario `root` y contraseña vacía, e indica en consola cómo corregirlo si la conexión falla.

La app instalada (`.dmg` / `.exe`) busca el archivo en la carpeta del usuario: `~/Library/Application Support/StorePro/` en macOS y `%APPDATA%\StorePro\` en Windows (también acepta `-Dstorepro.config=/ruta/config.properties`).

| Clave | Descripción |
|---|---|
| `db.url` | URL JDBC de `storepro_db` |
| `db.user` / `db.password` | Credenciales de MySQL |
| `app.recovery.pin` | PIN para "¿Olvidó su contraseña?" (vacío = recuperación deshabilitada) |
| `app.stock.minimo` | Umbral de alerta de stock bajo (por defecto 10) |
| `negocio.*` | Nombre, RUC, dirección, teléfono, título y pie de la boleta |
| `csv.separador` | `auto` (según la región), `,` o `;` |

#### 3. IntelliJ IDEA
1. **File → Open** y elija la carpeta del proyecto.
2. **File → Project Structure → Libraries → +**: agregue los `.jar` de `javafx-sdk/lib` y `mysql-connector-j-x.x.x.jar`.
3. **Project Structure → Modules → Sources**: `src` debe estar como *Sources* y `src/resources` como *Resources*. Si no lo está, clic derecho sobre `src/resources` → **Mark Directory as → Resources Root**.
4. Ejecute **`com.storepro.MainLauncher`** (clic derecho → *Run 'MainLauncher.main()'*).
   `MainLauncher` existe para poder ejecutar JavaFX desde el classpath sin configurar módulos.

> Si aparece *"JavaFX runtime components are missing"*, ejecute `MainLauncher` en lugar de `App`, o agregue en *VM options*:
> `--module-path /ruta/javafx-sdk/lib --add-modules javafx.controls,javafx.fxml`

#### Compilación rápida sin IDE

```bash
javac -Xlint:all -Werror -encoding UTF-8 -cp "<javafx-lib>/*:<mysql-connector>.jar" -d out $(find src -name "*.java")
```

La versión 1.0 compila con **cero errores y cero advertencias** con `-Xlint:all -Werror`.

#### Pruebas de seguridad

La batería de `test/` es un arnés propio (sin JUnit ni otras dependencias) con **253 pruebas**: 186 no necesitan base de datos y 67 corren contra la base aislada `storepro_audit_test`, que el script recrea desde `database/storepro.sql`. Nunca toca `storepro_db`.

```bash
cp test/config-pruebas.properties.example test/config-pruebas.properties
```

Complete `db.password` en ese archivo (está en `.gitignore`) y ejecute:

```bash
JAVAFX_LIB=/ruta/javafx-sdk-26.0.2/lib MYSQL_JAR=/ruta/mysql-connector-j-9.3.0.jar ./scripts/ejecutar-pruebas.sh bd
```

Sin `bd` corre solo las 186 pruebas que no usan MySQL. Termina con `Pruebas OK: 253 · Fallos: 0` y código de salida 0. Detalles en la sección 5.8 de [GUIA.md](GUIA.md).

---

## Credenciales de prueba

| Usuario | Contraseña | Rol | Acceso |
|---|---|---|---|
| `admin` | `admin123` | Administrador | Todos los módulos |
| `frank` | `venta123` | Cajero | Inventario y Caja |

Cliente genérico: **Público General** (se usa cuando no se ingresa DNI). Ejemplos de DNI registrados: `45879632`, `70123456`.

---

## Capturas

| Login (split-screen) | Panel en modo oscuro |
|---|---|
| ![Login](docs/screenshots/login.png) | ![Panel en modo oscuro](docs/screenshots/dashboard-oscuro.png) |

| Caja | Caja en modo oscuro |
|---|---|
| ![Caja](docs/screenshots/caja.png) | ![Caja en modo oscuro](docs/screenshots/caja-oscuro.png) |

| Inventario | Compras |
|---|---|
| ![Inventario](docs/screenshots/inventario.png) | ![Compras](docs/screenshots/compras.png) |

| Proveedores y catálogo | Clientes |
|---|---|
| ![Proveedores](docs/screenshots/proveedores.png) | ![Clientes](docs/screenshots/clientes.png) |

| Historial de ventas | Cierre de caja |
|---|---|
| ![Historial de ventas](docs/screenshots/historial.png) | ![Cierre de caja](docs/screenshots/cierre-caja.png) |

| Mantenimiento de productos | Empleados |
|---|---|
| ![Mantenimiento](docs/screenshots/mantenimiento.png) | ![Empleados](docs/screenshots/empleados.png) |

| Vista del Cajero (acceso restringido) |
|---|
| ![Cajero](docs/screenshots/cajero.png) |

---

## Reglas de negocio principales

- Cantidades, precio de venta, precio de costo y precio referencial deben ser **> 0** (un monto que redondea a S/ 0.00 tampoco es válido). El stock nunca puede ser **< 0**.
- Una venta no puede superar el stock disponible, contando lo que ya está en el carrito. Si el precio cambió mientras la venta estaba abierta, Caja actualiza el carrito y pide volver a cobrar.
- En Compras, el producto debe existir en la BD antes de agregarse. Cada compra actualiza el precio referencial del proveedor.
- Anular una venta devuelve el stock en la misma transacción; la venta queda como «Anulada» y no suma en reportes.
- DNI: 8 dígitos · RUC: 11 dígitos · Teléfono: 9 dígitos (opcional). Un cliente puede tener DNI o RUC.
- Categorías únicas sin distinguir mayúsculas, tildes ni espacios; una categoría con productos no se elimina.
- Productos, clientes y proveedores con historial (ventas o compras) no se eliminan. «Público General» no se modifica ni se elimina (también lo impiden triggers en MySQL).
- Reportes, Compras, Proveedores, Clientes, Mantenimiento y Empleados son solo para el Administrador; el Cajero usa Inventario y Caja.
