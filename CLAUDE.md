# CLAUDE.md — StorePro POS

Guía para sesiones futuras de desarrollo asistido. Léela antes de modificar código.

## Stack
- Java 25 (Temurin), JavaFX 26 (FXML + CSS), MySQL 8.0.16+ vía JDBC (`mysql-connector-j`).
- Proyecto IntelliJ sin Maven/Gradle: las librerías (JavaFX SDK, Connector/J) se agregan como *Project Libraries* (`.idea/` y `*.iml` están en `.gitignore`).
- Raíz de fuentes: `src/`. Raíz de recursos: `src/resources/` (las rutas en runtime son `/fxml/...` y `/css/...`).
- Punto de entrada en IntelliJ: `com.storepro.MainLauncher`, que delega en `App`.

## Arquitectura en capas (dependencias en un solo sentido)
```
controller  →  service  →  dao  →  MySQL
     ↘          ↘          ↘
            model / util
```
| Paquete | Responsabilidad | Prohibido |
|---|---|---|
| `controller` | Eventos de UI, binding de tablas, diálogos. Implementa `Refrescable` si recarga datos al mostrarse. | SQL, reglas de negocio, `new XxxDAO()` |
| `service` | Reglas de negocio, validaciones, control de roles (`SesionUsuario.requerirAdmin()`), totales. Lanza `NegocioException` con mensajes para el usuario. | Clases de JavaFX |
| `dao` | SQL parametrizado, transacciones, llamadas a SPs. Los métodos lanzan `SQLException`. | Validaciones de negocio, diálogos |
| `model` | POJOs y records. | Lógica de acceso a datos |
| `util` | `AlertaUtil` (diálogos), `ValidadorUI` (TextFormatters), `Validacion` (regex puras), `SesionUsuario`, `PasswordUtil`, `VistaUtil` (carga de FXML/CSS), `Configuracion`, `Formato`. | — |

- `service/Datos` traduce `SQLException` a `NegocioException` (duplicados, FK, CHECK, SIGNAL, conexión). Úsalo siempre: `Datos.ejecutar("contexto", () -> dao.metodo())`.
- `controller/TablaUtil` centraliza las columnas de producto, el pipeline Filtered/Sorted, el resaltado de stock bajo, el combo de productos y las pestañas de sección (`secciones`).
- `dao/Consultas` agrupa utilidades JDBC repetidas (conteos, `existe`, texto opcional → `NULL`, ID generado).
- Vistas con secciones: `mantenimiento.fxml` incluye `mant-productos`, `mant-categorias` y `mant-historial` con `fx:include` (cada una con su controller); `MantenimientoController` solo alterna pestañas y sincroniza secciones con callbacks (`setAlCambiar`).

## Reglas de negocio estrictas (NO romper)
1. Cantidad, precio de venta y precio de costo **> 0**. El stock **>= 0**. Se valida en 3 niveles: `TextFormatter` (UI), Service y `CHECK`/SP en MySQL.
2. Una venta nunca supera el stock: `VentaService.validarAgregar` considera lo acumulado en el carrito, y `VentaDAO` descuenta con `UPDATE … WHERE stock >= ?` y hace rollback si afecta 0 filas.
3. Administrador principal (`Usuario.ID_ADMIN_PRINCIPAL = 1`): no se elimina ni cambia de rol. El usuario en sesión no puede eliminarse ni quitarse el rol de Administrador. Se aplica en la UI **y** en `UsuarioService`.
4. Roles: `Administrador` (todo) y `Cajero` (solo Inventario y Caja). Los botones se ocultan en `MenuController` y cada servicio sensible llama a `SesionUsuario.requerirAdmin()`.
5. En Compras, el producto debe existir en la BD (`CompraService.validarItem`). Cada compra hace upsert en `proveedor_producto.precio_referencial`.
6. Anular una venta devuelve el stock en la misma transacción.
7. Formatos: DNI 8 dígitos, RUC 11, teléfono 9 (opcional → `NULL`). El cliente se identifica por `clientes.documento` (DNI **o** RUC). Cliente `id = 1` = "Público General": no se modifica ni se elimina (UI, `ClienteService` y triggers `trg_clientes_proteger_*`).
8. Contraseñas: siempre `PasswordUtil.hash()` (PBKDF2). Nunca compararlas en SQL ni guardarlas en `SesionUsuario`.
9. Categorías: nombre único sin distinguir mayúsculas, tildes ni espacios (`Validacion.normalizarEspacios` + colación `utf8mb4_unicode_ci`). No se elimina una categoría con productos (`CategoriaService` y FK `ON DELETE RESTRICT`).
10. No se eliminan productos, proveedores ni clientes con historial (ventas o compras): el servicio lo verifica con un conteo y la FK lo vuelve a impedir. Código de producto: 3 a 20 letras, dígitos o guiones.

## Convenciones
- Identificadores y mensajes en **español**. Dinero en `double` redondeado con `Validacion.redondear` y mostrado con `Formato.moneda` (`S/ 1,234.50`).
- JDBC: **siempre** `try-with-resources` para `Connection`, `PreparedStatement`, `CallableStatement` y `ResultSet`. En transacciones: `setAutoCommit(false)` → `commit` / `rollback` en `catch` → `setAutoCommit(true)` en `finally`. Nunca desactivar `FOREIGN_KEY_CHECKS`.
- Credenciales solo en `config.properties` (ignorado en Git). Para nuevas claves, añádelas a `Configuracion` y a `config.properties.example`.
- Diálogos solo vía `AlertaUtil`; carga de vistas solo vía `VistaUtil.loader("x.fxml")`.
- Nueva vista del dashboard: crear `src/resources/fxml/x.fxml` y su controller (que implemente `Refrescable`), añadirla al enum `MenuController.Vista` (indicando `soloAdmin`) y crear su botón en `menu.fxml`.
- Estilos: la fuente de verdad visual es `DESIGN.md`. Reutiliza las clases de `storepro.css` (`card`, `btn btn-primary|btn-success|btn-danger|btn-secondary`, `field-label`, `hint`, `hint-ok`, `hint-error`, `badge`, `metric-*`). Todo color es un token `-sp-*` definido dos veces: modo claro en `.root, .dialog-pane` y modo oscuro en `.tema-oscuro`. Nunca pongas un hex en una regla de componente ni `setStyle` con colores en un controller.
- Tema: `controller/Tema` alterna Claro/Oscuro en tiempo real (y lo recuerda con `Preferences`); toda raíz nueva de escena llama a `Tema.aplicar(raiz)` en su `initialize()`. Íconos: solo `controller/Iconos` (SVG lineal, clase `icono`); prohibido usar emojis o caracteres Unicode como íconos.

## Base de datos
- Script maestro único y reproducible: `database/storepro.sql` (recrea tablas, SPs, vista y datos de prueba). Cualquier cambio de esquema se hace ahí.
- SPs con contrato fijo usados por Java: `sp_actualizar_producto(id, nombre, precio, stock)` y `sp_agregar_stock(id, cantidad)`. La edición completa de un producto llama al SP y actualiza código, costo y categoría en la **misma transacción** (`ProductoDAO.actualizarProducto`).
- Usuarios de prueba: `admin/admin123` (Administrador), `frank/venta123` (Cajero).

## Compilación rápida sin IDE (verificación)
```bash
javac -Xlint:all -encoding UTF-8 -cp "<javafx-lib>/*:<mysql-connector>.jar" -d out $(find src -name "*.java")
java -cp "out:src/resources:<javafx-lib>/*:<mysql-connector>.jar" com.storepro.MainLauncher
```
