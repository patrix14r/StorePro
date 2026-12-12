# Guía de uso — StorePro POS

Guía práctica para dejar la bodega lista: datos del negocio en la boleta, impresora, exportación a Excel, instalación en Windows y macOS y cómo generar los instaladores. Incluye además el mapa técnico: cómo se construyó StorePro y en qué archivo vive cada concepto de POO y de base de datos (sección 6).

---

## 1. Datos de la bodega en la boleta

La boleta toma el nombre, el RUC y los demás datos del archivo **`config.properties`** (el mismo donde se configuró la base de datos). Dónde está depende de cómo se ejecuta StorePro:

| Cómo se ejecuta | Dónde va `config.properties` |
|---|---|
| App instalada en **macOS** (`.dmg`) | `~/Library/Application Support/StorePro/config.properties` |
| App instalada en **Windows** (`.exe` / `.msi`) | `%APPDATA%\StorePro\config.properties` |
| Desde IntelliJ (desarrollo) | Carpeta principal del proyecto |

La app instalada crea ese archivo (una plantilla) la primera vez que se abre sin configuración; la sección 5 explica cómo encontrarlo.

1. Abra `config.properties` con un editor de texto (TextEdit en macOS, Bloc de notas en Windows).
2. Agregue o cambie estas líneas (puede copiarlas de `config.properties.example`):

   ```properties
   negocio.nombre=Bodega Santa Rosa
   negocio.ruc=10456789012
   negocio.direccion=Jr. Los Pinos 245, San Juan de Lurigancho
   negocio.telefono=987654321
   negocio.comprobante.titulo=TICKET DE VENTA
   negocio.comprobante.pie=Gracias por su compra
   ```

3. Guarde el archivo **en UTF-8** para que las tildes y la ñ salgan bien:
   - **TextEdit (macOS):** menú Formato › Convertir en texto normal; al guardar, elija la codificación *Unicode (UTF-8)*.
   - **Bloc de notas (Windows):** Archivo › Guardar como › Codificación *UTF-8*.
4. Cierre StorePro y vuelva a abrirlo: los datos se leen al iniciar.

| Clave | Para qué sirve | ¿Obligatoria? |
|---|---|---|
| `negocio.nombre` | Nombre en grande arriba de la boleta | Sí (si falta, sale "StorePro POS") |
| `negocio.ruc` | RUC de la bodega (11 dígitos) | No |
| `negocio.direccion` | Dirección del local | No |
| `negocio.telefono` | Teléfono de contacto | No |
| `negocio.comprobante.titulo` | Título del comprobante | No (por defecto, "TICKET DE VENTA") |
| `negocio.comprobante.pie` | Mensaje al final | No |

Los campos opcionales que deje vacíos no se imprimen.

> **Importante (SUNAT):** la boleta de StorePro es un **comprobante interno** para el cliente y para su control. No reemplaza a la boleta o factura **electrónica** de SUNAT. Si su negocio está obligado a emitir comprobantes electrónicos, siga emitiéndolos con su sistema autorizado (por ejemplo, SEE-SOL o su proveedor OSE). Por eso el título por defecto es "TICKET DE VENTA".

---

## 2. Imprimir boletas

### Dónde se imprime

- **Caja:** al cobrar (F9 o botón *Cobrar*) se confirma el total y, si quiere, el **efectivo recibido** para calcular el vuelto. Después aparece el resumen de la venta con **Imprimir boleta**, **Guardar comprobante** y **Nueva venta** (Enter). Si escanea el siguiente producto con el resumen abierto, empieza la siguiente venta sola.
- **Reportes › Historial de ventas** (solo Administrador): elija una venta y pulse **Imprimir boleta** o **Guardar**. Sirve para reimprimir cualquier venta; si fue anulada, la boleta lo indica.

Un cajero solo puede imprimir las boletas de las ventas que él mismo cobró. Las reimpresiones de ventas pasadas las hace el Administrador desde Reportes.

### Impresora térmica de 80 mm (ticketera)

La boleta está diseñada para el rollo de **80 mm** (72 mm de área imprimible). Funciona con cualquier ticketera que tenga **driver para macOS o Windows** (Epson TM-T20, Bixolon, Xprinter, 3nStar, etc.).

**macOS**
1. Conecte la impresora por USB (o a la misma red si es Ethernet/Wi-Fi) y enciéndala.
2. Instale el driver del fabricante para macOS (en la web del fabricante, sección *Drivers* o *Soporte*).
3. Abra **Ajustes del Sistema › Impresoras y escáneres › Agregar impresora** y elíjala.
4. En StorePro pulse **Imprimir boleta**. En el diálogo:
   - elija la ticketera,
   - en **Tamaño del papel** elija el rollo de 80 mm (el nombre depende del driver: "80 x 297 mm", "Roll Paper 80 mm", etc.),
   - deje la **escala al 100 %**.
5. El diálogo recuerda la última impresora elegida.

**Windows**
1. Instale el driver del fabricante (en Windows suele traer un instalador).
2. Revise que aparezca en **Configuración › Bluetooth y dispositivos › Impresoras y escáneres**.
3. En las **Preferencias de impresión** de la ticketera, elija el papel de 80 mm (*Roll Paper 80 x 297 mm* o similar) y active el **corte automático** si su modelo lo tiene.
4. Opcional: márquela como **predeterminada** para que ya venga elegida.

> Si la ticketera solo trae driver "ESC/POS" sin driver de sistema, StorePro no podrá usarla: necesita que aparezca como impresora normal en macOS o Windows.

### Impresora normal (A4 o carta)

También funciona con cualquier impresora de hojas. La boleta sale con el ancho de un ticket (7,2 cm) arriba a la izquierda de la hoja; si la venta es muy larga continúa en otra hoja sin cortar ninguna línea.

### Sin impresora todavía: "Guardar comprobante"

Si el equipo no tiene impresora, StorePro le ofrece **guardar la boleta como archivo** (`boleta-000123.html`). Ese archivo:

- se abre con cualquier navegador (Safari, Chrome, Edge) y muestra la boleta tal cual;
- tiene un botón **Imprimir** para imprimirla cuando tenga impresora;
- desde el diálogo de impresión del navegador se puede **guardar como PDF** para enviarla por WhatsApp o correo.

### Problemas frecuentes

| Problema | Solución |
|---|---|
| "No hay ninguna impresora instalada" | Instale la impresora en el sistema (pasos de arriba) o use *Guardar comprobante*. |
| La boleta sale muy pequeña en la ticketera | El papel elegido es A4. Cambie el tamaño de papel al rollo de 80 mm. |
| Sale cortada a la derecha | Revise que la escala esté en 100 % y que el papel sea de 80 mm (no de 58 mm). |
| Sale una hoja larga en blanco | Active el corte automático o el modo "rollo" en las preferencias del driver. |
| Las tildes salen mal en la boleta | Guarde `config.properties` en UTF-8 (sección 1). |

---

## 3. Exportar reportes a Excel (CSV)

Hay un botón **Exportar CSV** en:

| Vista | Qué exporta | Quién |
|---|---|---|
| **Inventario** | Los productos que se ven con los filtros actuales (búsqueda, categoría, stock bajo/agotado): código, producto, categoría, precio de venta, stock y estado. No incluye el costo. | Administrador y Cajero |
| **Reportes › Historial de ventas** | **Todas** las ventas del rango y filtros elegidos (no solo las 500 de la pantalla): N°, fecha, cliente, documento, cajero, unidades, total, estado y anulación. | Administrador |
| **Reportes › Cierre de caja** | El cierre en pantalla (día o mes): resumen financiero, ventas por cajero y más vendidos. | Administrador |

### Cómo abrirlo en Excel

1. Pulse **Exportar CSV**, elija la carpeta (por defecto, *Documentos*) y guarde.
2. StorePro pregunta si quiere abrirlo: diga que sí, o haga doble clic en el archivo.
3. Excel lo abre con tildes, ñ y "S/" correctos (el archivo va en UTF-8 con BOM).

Detalles útiles:

- Los montos son **números** (se pueden sumar y graficar). La moneda va en el título de la columna: "Total (S/)".
- Los **códigos de barras y DNI/RUC** se guardan como texto: Excel no borra el 0 inicial de un DNI ni muestra un código como 7,75E+12.
- Las fechas van como `2026-12-11 14:30`, que Excel reconoce en cualquier configuración regional.

### Si Excel muestra todo en una sola columna

Excel separa las columnas según la región del equipo (coma o punto y coma). StorePro lo detecta solo (`csv.separador=auto`), pero si su Excel está configurado distinto que el sistema, fíjelo en `config.properties`:

```properties
# Región con coma decimal (España, Argentina, Chile…): punto y coma
csv.separador=;
# Región con punto decimal (Perú, México, EE. UU.…): coma
csv.separador=,
```

Reinicie StorePro y vuelva a exportar.

---

## 4. Pantalla completa y atajos (macOS y Windows)

StorePro puede usarse en pantalla completa (macOS: botón verde de la ventana o ⌃⌘F; Windows: botón *Maximizar*). Los avisos y confirmaciones se abren encima de la misma ventana y el cobro se confirma dentro de la vista de Caja, así que **no saltan a otro escritorio** en macOS ni quedan escondidos detrás de la ventana en Windows. Los mensajes largos se muestran completos (en Windows ya no se cortan con "…"). El diálogo de *Guardar* se abre pegado a la ventana de StorePro; el de *Imprimir* es el del sistema operativo.

| Atajo | macOS | Windows |
|---|---|---|
| Buscador rápido | ⌘K | Ctrl K |
| Volver al buscador de Caja | F2 | F2 |
| Cobrar | F9 | F9 |

El menú lateral muestra el atajo del buscador con la tecla de cada sistema.

---

## 5. Instalar y ejecutar StorePro en Windows y macOS

StorePro tiene dos partes: la **base de datos MySQL** (se instala una vez) y la **app** (el instalador `.dmg` o `.exe`). La app lleva su propio Java y JavaFX: **no hace falta instalar Java** en el equipo de la bodega.

### 5.1 Base de datos (una sola vez)

**Windows**
1. Descargue **MySQL Installer** desde <https://dev.mysql.com/downloads/installer/> y elija *Server* y *Workbench*.
2. Durante la instalación, anote la contraseña de `root`.
3. Abra **MySQL Workbench**, conéctese, abra `database\storepro.sql` (menú *File › Open SQL Script*) y ejecútelo completo con el rayo ⚡.

**macOS**
1. Instale MySQL con el instalador `.dmg` de <https://dev.mysql.com/downloads/mysql/> o, si usa Homebrew:
   ```bash
   brew install mysql
   ```
   ```bash
   brew services start mysql
   ```
2. Cree la base de datos desde la carpeta del proyecto (o use MySQL Workbench como en Windows):
   ```bash
   mysql -u root -p < database/storepro.sql
   ```

> ⚠️ El script **recrea** `storepro_db`: ejecútelo solo la primera vez (borra los datos existentes).

### 5.2 macOS: instalar con el `.dmg`

1. Haga doble clic en **`StorePro POS-1.0.0.dmg`** y arrastre **StorePro POS** a la carpeta **Aplicaciones**.
2. Abra StorePro desde *Aplicaciones* o Launchpad. La primera vez macOS avisa que la app es de un "desarrollador no identificado" (aún no está firmada):
   - **macOS 15 o posterior:** abra *Ajustes del Sistema › Privacidad y seguridad*, baje hasta el aviso de StorePro y pulse **Abrir igualmente**.
   - **macOS 14 o anterior:** clic derecho sobre la app › **Abrir** › **Abrir**.
3. La primera apertura crea la plantilla de configuración. Para editarla, en Finder use el menú **Ir › Ir a la carpeta…**, pegue `~/Library/Application Support/StorePro` y abra `config.properties` con TextEdit. Complete al menos `db.password` (la contraseña de MySQL) y los datos del negocio.
4. Cierre StorePro (⌘Q) y vuelva a abrirlo.

### 5.3 Windows: instalar con el `.exe` (o `.msi`)

1. Haga doble clic en **`StorePro POS-1.0.0.exe`**. Si aparece *"Windows protegió su PC"* (SmartScreen, porque el instalador aún no está firmado), pulse **Más información › Ejecutar de todas formas**.
2. Elija la carpeta (o deje la propuesta) y acepte crear el acceso directo en el escritorio. Se instala **para el usuario actual, sin pedir permisos de administrador**, y aparece en el menú Inicio dentro de *StorePro*.
3. Abra StorePro una vez: crea la plantilla de configuración. Para editarla, pulse **Windows + R**, escriba `%APPDATA%\StorePro` y pulse Enter; abra `config.properties` con el Bloc de notas, complete `db.password` y los datos del negocio y guárdelo con **codificación UTF-8**.
4. Cierre StorePro y vuelva a abrirlo.
5. Para desinstalar: *Configuración › Aplicaciones › Aplicaciones instaladas › StorePro POS › Desinstalar*. Su `config.properties` y la base de datos no se borran.

Para actualizar, instale la versión nueva encima: reemplaza a la anterior y conserva la configuración.

### 5.4 Ejecutar desde el código (desarrollo)

En ambos sistemas: IntelliJ IDEA con el JDK 25, las librerías de JavaFX y Connector/J, y `com.storepro.MainLauncher` como clase principal (paso a paso en el `README.md`). En ese modo `config.properties` se lee de la carpeta del proyecto.

### 5.5 Generar los instaladores

`jpackage` (incluido en el JDK) **solo genera el instalador del sistema donde se ejecuta**: el `.dmg` se genera en una Mac y el `.exe`/`.msi` en un PC con Windows. Para generar los dos desde cualquier lugar, use GitHub Actions (5.6).

**Necesita (en ambos sistemas):**
- **JDK 25** (Temurin): <https://adoptium.net>
- **JavaFX jmods 26.0.2** para su sistema, en <https://gluonhq.com/products/javafx/> (tipo *jmods*, no *SDK*). En Mac elija la arquitectura de su equipo: *aarch64* (Apple Silicon) o *x64* (Intel). Descomprímalo: queda una carpeta `javafx-jmods-26.0.2`.
- **MySQL Connector/J 9.3.0** (`mysql-connector-j-9.3.0.jar`): <https://dev.mysql.com/downloads/connector/j/> (*Platform Independent*).
- **Solo Windows:** **WiX Toolset** (3.14, o 4/5) para crear el `.exe`/`.msi`: <https://wixtoolset.org>.

**macOS** (Terminal, desde la carpeta del proyecto):
```bash
export JAVAFX_JMODS="$HOME/javafx-jmods-26.0.2"
export MYSQL_JAR="$HOME/mysql-connector-j-9.3.0/mysql-connector-j-9.3.0.jar"
./scripts/empaquetar-mac.sh
```
Resultado: `dist/StorePro POS-1.0.0.dmg` (unos 50 MB). Opciones: `./scripts/empaquetar-mac.sh app-image` genera solo la `.app` (más rápido, para probar); `STOREPRO_VERSION=1.1.0` cambia la versión; `MAC_SIGN_IDENTITY="Developer ID Application: Su Nombre (TEAMID)"` firma la app si tiene ese certificado.

**Windows** (PowerShell, desde la carpeta del proyecto):
```powershell
$env:JAVAFX_JMODS = "C:\javafx-jmods-26.0.2"
$env:MYSQL_JAR    = "C:\libs\mysql-connector-j-9.3.0.jar"
.\scripts\empaquetar-windows.ps1 -Tipo exe
```
Use `-Tipo msi` para un `.msi` o `-Tipo app-image` para una carpeta sin instalador (no necesita WiX). Si PowerShell no permite ejecutar scripts, use el lanzador, que no cambia la política del equipo:
```bat
scripts\empaquetar-windows.bat exe
```
Resultado: `dist\StorePro POS-1.0.0.exe` (o `.msi`).

Ambos scripts compilan el código, empaquetan FXML y CSS, y **nunca incluyen su `config.properties`** (con la contraseña de MySQL): solo la plantilla `config.properties.example`. Las carpetas `build/` y `dist/` están en `.gitignore`.

### 5.6 Generar ambos instaladores con GitHub Actions

El repositorio incluye `.github/workflows/build-installers.yml`, que se ejecuta a mano:

1. En GitHub, abra la pestaña **Actions › Instaladores StorePro › Run workflow**.
2. Revise la versión (y, si hace falta, las de JavaFX y Connector/J) y pulse **Run workflow**.
3. Al terminar (unos 10 minutos), descargue los artefactos de la ejecución: **StorePro-macOS-aarch64** y **StorePro-macOS-x64** (`.dmg`) y **StorePro-Windows-x64** (`.exe` y `.msi`).

El workflow descarga JDK 25, los JavaFX jmods de Gluon y Connector/J de Maven Central; no necesita ninguna credencial.

### 5.7 Problemas frecuentes de instalación

| Problema | Solución |
|---|---|
| "No se pudo conectar con la base de datos" | MySQL no está iniciado, o falta `db.password` en el `config.properties` de la carpeta del usuario (5.2 / 5.3). |
| macOS: "no se puede abrir porque es de un desarrollador no identificado" | *Ajustes del Sistema › Privacidad y seguridad › Abrir igualmente* (5.2). |
| Windows: "Windows protegió su PC" | *Más información › Ejecutar de todas formas* (5.3). |
| La app se abre y se cierra sola | Ejecútela desde una terminal para ver el mensaje: en macOS `"/Applications/StorePro POS.app/Contents/MacOS/StorePro POS"`; en Windows genere una versión de prueba con `-Tipo app-image` y ejecute `StorePro POS.exe` desde PowerShell. |
| El script dice que falta `javafx.controls.jmod` | Descargó el *SDK* de JavaFX en vez de los *jmods*, o `JAVAFX_JMODS` apunta a otra carpeta. |
| Windows: "Para generar .exe se necesita WiX Toolset" | Instale WiX y abra una consola nueva, o use `-Tipo app-image`. |
| Tildes raras en la boleta | Guarde `config.properties` en UTF-8 (sección 1). |

### 5.8 Ejecutar las pruebas de seguridad (antes de cada versión)

La carpeta `test/` tiene la batería de **253 pruebas** de la auditoría de la versión 1.0. Es un arnés propio, sin JUnit: cada prueba imprime `[OK]` o `[FALLA]` y al final aparece el resumen. Conviene ejecutarla antes de generar los instaladores.

| Grupo | Pruebas | ¿Necesita MySQL? |
|---|---|---|
| Boleta (XSS), CSV, rutas Windows/macOS, contraseñas, entradas extremas, bloqueo de intentos, mensajes sin detalles técnicos, vuelto, control de acceso por rol | 186 | No |
| Inyección SQL, autenticación, registros protegidos por triggers, concurrencia (dos cajas, dos administradores), rollback, límites contra la BD, conexiones | 67 | Sí |

**Necesita:** JDK 25, la carpeta `lib` del **JavaFX SDK** 26 (los `.jar`, no los jmods), `mysql-connector-j-9.3.0.jar` y, para las pruebas con BD, el cliente `mysql` en el PATH.

1. Cree la configuración de pruebas (una sola vez) y complete `db.password`; el archivo está en `.gitignore`:
   ```bash
   cp test/config-pruebas.properties.example test/config-pruebas.properties
   ```
2. Ejecute la batería completa (macOS o Linux):
   ```bash
   JAVAFX_LIB="$HOME/javafx-sdk-26.0.2/lib" MYSQL_JAR="$HOME/mysql-connector-j-9.3.0/mysql-connector-j-9.3.0.jar" ./scripts/ejecutar-pruebas.sh bd
   ```
   Sin `bd` corre solo las 186 pruebas que no usan MySQL.
3. Resultado esperado: `Pruebas OK: 253 · Fallos: 0`. Si algo falla, la línea `FALLO:` indica la sección y la prueba.

El modo `bd` **recrea** la base `storepro_audit_test` desde `database/storepro.sql` (cambiando solo el nombre de la base). El script se niega a continuar si `db.url` no apunta a `storepro_audit_test`, y las propias pruebas lo vuelven a comprobar: los datos reales de `storepro_db` nunca se tocan. Todo lo que generan queda en `build/pruebas/`.

En Windows, ejecute el script desde Git Bash o WSL, o compile y ejecute a mano con `javac`/`java` siguiendo los mismos pasos del script (en el classpath de Windows el separador es `;`).

---

## 6. Arquitectura, evolución y mapa de conceptos de POO

Esta sección es para quien estudia o mantiene el código: cómo se construyó StorePro y en qué archivo vive cada concepto de Programación Orientada a Objetos y de base de datos. Las rutas son relativas a `src/com/storepro/` salvo que se indique otra cosa.

### 6.1 Cómo se construyó, paso a paso

| Paso | Qué se hizo | Dónde quedó |
|---|---|---|
| **1. Base de datos** | Se diseñó el modelo relacional (categorías, productos, usuarios, clientes, proveedores, la tabla N:M `proveedor_producto`, ventas y compras con su detalle) con claves foráneas, `CHECK` de precios y formatos, dos procedimientos almacenados y una vista. Todo en un único script reproducible. | `database/storepro.sql` |
| **2. Modelo** | Clases y *records* que representan las tablas y los resultados de reportes, con atributos privados y la jerarquía `Persona` → `Cliente`. | `model/` |
| **3. Acceso a datos (DAO)** | Una clase DAO por entidad, con SQL parametrizado, `try-with-resources` y transacciones. `Conexion` lee las credenciales de `config.properties`; `Consultas` agrupa utilidades JDBC repetidas. | `dao/` |
| **4. Reglas de negocio (Service)** | Validaciones en tres niveles, control de roles (`SesionUsuario.requerirAdmin()`), totales, bloqueo de intentos y traducción de errores de MySQL a mensajes para el usuario (`Datos`). | `service/`, `util/Validacion.java` |
| **5. Interfaz (MVC con FXML)** | Una vista FXML por pantalla, cada una con su controller; el menú lateral carga las vistas en el centro de la ventana y las recarga al mostrarse (`Refrescable`). | `controller/`, `src/resources/fxml/` |
| **6. Seguridad** | Contraseñas PBKDF2, bloqueo progresivo de login y PIN, cuentas y registros protegidos (servicio + triggers), alertas sin detalles técnicos. | `util/PasswordUtil.java`, `service/ControlIntentos.java`, `service/UsuarioService.java`, triggers del script SQL |
| **7. Fase 1: diseño** | Tema Claro/Oscuro en tiempo real con *tokens* de color, panel responsivo y filtros de Inventario. | `controller/Tema.java`, `src/resources/css/storepro.css`, `DESIGN.md` |
| **8. Fase 2: CRUDs** | Productos, categorías, proveedores (con su catálogo y precio referencial) y clientes. | `ProductosController`, `CategoriasController`, `ProveedoresController`, `ClientesController` y sus servicios |
| **9. Fase 3: analítica** | Ganancia con costo histórico (`detalle_ventas.costo_unitario`), panel 7 días / mes / 6 meses, historial con anulación y cierre de caja. | `dao/ReporteDAO.java`, `service/ReporteService.java`, `service/DashboardService.java` |
| **10. Fase 4: caja y documentos** | Cobro en capa modal con vuelto, boleta de 72 mm (impresión y HTML) y exportación CSV. | `controller/CajaController.java`, `util/TicketUtil.java`, `util/CsvUtil.java` |
| **11. Fase 5: multiplataforma y empaquetado** | Rutas con `Path`, UTF-8 explícito, configuración en la carpeta del usuario, atajos por sistema e instaladores con `jpackage` (local y GitHub Actions). | `util/Plataforma.java`, `util/Configuracion.java`, `scripts/`, `.github/workflows/build-installers.yml` |
| **12. Cierre v1.0** | Tema azul eléctrico, login *split-screen*, íconos oficiales (`.png`, `.icns`, `.ico`), auditoría de precios «cero no es un precio» y 253 pruebas de seguridad superadas. | `src/resources/images/`, `util/Validacion.java`, `test/`, `scripts/ejecutar-pruebas.sh` |

### 6.2 Mapa de conceptos de POO y de base de datos

| Concepto | Dónde vive | Cómo se aplica |
|---|---|---|
| **Clase y objeto** | `model/Producto.java`, `model/Venta.java`, `model/DetalleVenta.java` | Cada fila de la BD se convierte en un objeto (`new Producto(...)`) que viaja entre capas. |
| **Encapsulamiento** | `model/` (por ejemplo `Producto`, `Cliente`, `Usuario`) | Atributos `private` con *getters* y *setters*; `Persona` usa `protected` para que solo sus subclases accedan a `id`, `nombre` y `numDocumento`. Las clases utilitarias (`Validacion`, `ValidadorUI`, `AlertaUtil`) tienen constructor privado. `SesionUsuario` guarda el usuario en sesión sin exponer su contraseña. |
| **Herencia** | `model/Persona.java` → `model/Cliente.java` | `Cliente extends Persona` hereda `id`, `nombre` y `numDocumento`, reutiliza sus constructores con `super(...)` y agrega teléfono, dirección y reglas propias (`getTipoDocumento()`, `esPublicoGeneral()`). También hay herencia en las excepciones: `NegocioException extends RuntimeException`, `VentaService.PrecioCambiadoException extends NegocioException` y `dao/StockInsuficienteException extends SQLException`. |
| **Polimorfismo** | `controller/Refrescable.java` + `controller/MenuController.java` (línea ~209) | 13 controllers implementan la interfaz `Refrescable`; el menú no sabe qué vista tiene delante y solo llama `r.refrescar()` (`instanceof Refrescable r`): cada vista recarga sus datos a su manera. |
| **Polimorfismo (sobrescritura y excepciones)** | `model/Proveedor.java`, `model/Categoria.java` (`@Override toString()`); `service/VentaService.java` (línea ~151); `controller/CajaController.java` (línea ~446) | `toString()` sobrescrito decide cómo se muestra el objeto en un `ComboBox`. `catch (StockInsuficienteException e)` atrapa un caso particular de `SQLException`, y Caja atrapa `PrecioCambiadoException` antes que cualquier otra `NegocioException`. |
| **Interfaces funcionales y genéricos** | `service/Datos.java` | `Datos.ejecutar("contexto", () -> dao.metodo())` recibe una lambda (`Operacion<T>`, genérica) y traduce la `SQLException` a `NegocioException` en un solo lugar. |
| **Records y enums** | `model/ResumenDashboard.java`, `model/CierreCaja.java`, `model/Comprobante.java` (records); `model/EstadoVenta.java`, `model/PeriodoGrafico.java`, `MenuController.Vista` (enums) | Datos inmutables de reportes como *records*; estados y periodos como `enum` con atributos (cada `Vista` sabe su FXML, su título y si es solo para Administrador). |
| **Colecciones** | `ArrayList`: listados de todos los DAO (por ejemplo `dao/ClienteDAO.java`). `LinkedHashMap`: `service/VentaService.java` y `service/CompraService.java` (suman cantidades por producto conservando el orden). `EnumMap`: `controller/MenuController.java` (botón y controller por vista). `ObservableList`: `controller/CajaController.java` (catálogo y carrito). `FilteredList` / `SortedList`: `controller/TablaUtil.java` | Los DAO devuelven `List<…>`; la UI las envuelve en `ObservableList` para que las tablas se actualicen solas, y `TablaUtil` arma el *pipeline* `ObservableList → FilteredList → SortedList → TableView` para buscar y ordenar en tiempo real. |
| **Patrón DAO** | `dao/` (`ProductoDAO`, `VentaDAO`, `CompraDAO`, `ClienteDAO`, `ReporteDAO`, …), `dao/Conexion.java`, `dao/Consultas.java` | Todo el SQL vive aquí y nada más; los métodos lanzan `SQLException`. Ningún controller crea un DAO. |
| **Capa Service** | `service/` (`ProductoService`, `VentaService`, `CompraService`, `UsuarioService`, `ReporteService`, …) | Reglas de negocio y roles. Es la única capa que usan los controllers; lanza `NegocioException` con mensajes en español para el usuario. No importa clases de JavaFX. |
| **MVC con FXML** | Vista: `src/resources/fxml/*.fxml` + `src/resources/css/storepro.css`. Controlador: `controller/` (`@FXML`, `fx:controller`). Modelo: `model/` + `service/` | Por ejemplo `caja.fxml` declara `fx:controller="com.storepro.controller.CajaController"`; las vistas se cargan solo con `util/VistaUtil.loader("x.fxml")`. Las secciones (Mantenimiento, Reportes) usan `fx:include`. |
| **`PreparedStatement`** | Todos los DAO (por ejemplo `dao/ClienteDAO.java`, `dao/VentaDAO.java`) | SQL con parámetros `?` y `setString`/`setInt`/`setDouble`: los datos nunca se concatenan al SQL, por eso no hay inyección. |
| **`CallableStatement` (2 procedimientos almacenados)** | `dao/ProductoDAO.java` → `{CALL sp_actualizar_producto(?, ?, ?, ?)}` (línea ~65). `dao/CompraDAO.java` → `{CALL sp_agregar_stock(?, ?)}` (línea ~50). Definidos en `database/storepro.sql` | `con.prepareCall(...)` ejecuta el SP. `sp_actualizar_producto` valida nombre, precio > 0 y stock ≥ 0 con `SIGNAL`; `sp_agregar_stock` exige cantidad > 0 y suma el stock de cada línea de compra. |
| **Transacciones ACID (`commit` / `rollback`)** | `dao/VentaDAO.java` (`registrarVenta`, `anularVenta`), `dao/CompraDAO.java` (`registrarCompra`), `dao/ProductoDAO.java` (`actualizarProducto`); `dao/Consultas.java` (`revertir`, `restaurarAutoCommit`) | `setAutoCommit(false)` → cabecera, detalle y stock → `commit()`; ante cualquier error, `Consultas.revertir` hace `rollback()` y en `finally` se restaura el *autocommit*. El stock se descuenta con `UPDATE … WHERE stock >= ?`: si afecta 0 filas, la venta entera se revierte. |
| **Triggers de MySQL** | `database/storepro.sql`: `trg_clientes_proteger_actualizacion` / `_eliminacion`, `trg_usuarios_proteger_principal_actualizacion` / `_eliminacion`, `trg_ventas_proteger_eliminacion`, `trg_ventas_proteger_anulada` | Última línea de defensa en la BD aunque alguien salte la app: «Público General» y el Administrador principal no se borran ni se degradan, las ventas no se eliminan y una venta anulada ya no cambia. Lanzan `SIGNAL SQLSTATE '45000'`, que `service/Datos.java` traduce a un mensaje claro. |
| **Restricciones `CHECK` y claves foráneas** | `database/storepro.sql` (`ck_productos_precio_*`, `ck_pp_precio`, `ck_dv_*`, `ck_dc_*`, `FOREIGN KEY … ON DELETE RESTRICT`) | Precios y cantidades > 0, stock ≥ 0, formatos de DNI/RUC/teléfono y estados válidos se vuelven a exigir en MySQL; una categoría con productos o un producto con ventas no se puede borrar. |
| **Visibilidad de paquete en las pruebas** | `test/com/storepro/…` (mismos paquetes que `src/`), `test/com/storepro/service/PruebasPuente.java` | Las pruebas se declaran en los mismos paquetes que el código, así pueden usar miembros *package-private* (sin `public`) como `Datos.ejecutar` sin abrir la API de la aplicación. |
| **Validación en 3 niveles** | UI: `util/ValidadorUI.java` (`TextFormatter`). Service: `util/Validacion.java` (`esPrecioValido`, `MAX_*`). BD: `CHECK` y SPs | La misma regla («cero no es un precio») se aplica al escribir, al guardar y en la base de datos. |

### 6.3 Recorrido de una venta por las capas

1. **Vista** (`caja.fxml`): el cajero escanea un código y pulsa F9.
2. **Controller** (`CajaController`): lee los campos con `ValidadorUI`, muestra la capa de cobro y llama `ventaService.registrarVenta(carrito, idCliente)`.
3. **Service** (`VentaService`): exige sesión, revalida cantidades y precios, compara el precio con el catálogo actual (si cambió, `PrecioCambiadoException`) y calcula el total.
4. **DAO** (`VentaDAO.registrarVenta`): abre una transacción, inserta la cabecera y el detalle (copiando `costo_unitario` con `INSERT … SELECT`), descuenta el stock con `UPDATE … WHERE stock >= ?` y hace `commit` o `rollback`.
5. **MySQL**: los `CHECK` y las claves foráneas validan cada fila; los triggers impiden borrar la venta después.
6. **De vuelta en la vista**: Caja muestra el resumen con *Imprimir boleta* (`TicketUtil`) y *Nueva venta*.

---

## 7. Siguientes pasos recomendados

### Pendientes tras la versión 1.0

- **Ícono de la app** (resuelto en 1.0): los íconos oficiales viven en `src/resources/images/`. `storepro-icon.png` es el ícono de la ventana (lo carga `App`); `storepro.icns` (macOS) y `storepro.ico` (Windows) los pasan los scripts a jpackage con `--icon` y no entran al jar. En el `.dmg` generado, `Info.plist` apunta a `StorePro POS.icns`, que es idéntico a `storepro.icns`. Si falta uno, el script avisa y usa el ícono genérico de Java.
- **Firma y notarización**: firmar el `.dmg` con un *Developer ID* de Apple (`MAC_SIGN_IDENTITY`, ver sección 5.5) y notarizarlo con `xcrun notarytool`; firmar el `.exe`/`.msi` con un certificado de firma de código (Authenticode). Así macOS y Windows dejan de mostrar el aviso de "desarrollador no identificado".
- **Respaldo de la base de datos**: botón o tarea diaria con `mysqldump` y restauración guiada.
- **Migración a Maven o Gradle** si el proyecto crece (los scripts ya compilan sin IntelliJ).

### Mejoras futuras

- **Comprobantes electrónicos SUNAT** (boleta y factura) mediante un proveedor OSE/PSE, con serie y correlativo oficiales.
- **Impresión directa ESC/POS** (sin diálogo, con apertura del cajón de dinero y corte de papel).
- **Impresión automática** al cobrar, configurable.
- **Productos sin código de barras y venta por peso** (decisión abierta en `PRODUCT.md`): códigos internos o accesos rápidos en Caja y cantidades en kg.
- **Medios de pago** (efectivo, Yape/Plin, tarjeta) registrados por venta y desglosados en el cierre de caja.
- **Apertura y cierre de turno** con monto inicial de caja y arqueo (efectivo contado vs. esperado).
- **Exportación a PDF** del cierre de caja y del historial.
- **Pruebas en JUnit y en CI**: la batería de 253 pruebas ya vive en `test/` (sección 5.8). Si el proyecto migra a Maven o Gradle, conviene pasarla a JUnit 5 y ejecutarla en GitHub Actions antes de generar los instaladores.
