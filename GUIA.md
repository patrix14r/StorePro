# Guía de uso — StorePro POS

Guía práctica para dejar la bodega lista: datos del negocio en la boleta, impresora, exportación a Excel y próximos pasos.

---

## 1. Datos de la bodega en la boleta

La boleta toma el nombre, el RUC y los demás datos del archivo **`config.properties`**, en la carpeta principal del programa (la misma donde se configuró la base de datos).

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

## 4. Pantalla completa en macOS

StorePro puede usarse en pantalla completa (botón verde de la ventana o ⌃⌘F). Los avisos y confirmaciones se abren encima de la misma ventana y el cobro se confirma dentro de la vista de Caja, así que **ya no saltan a otro escritorio**. El diálogo de *Guardar* se abre pegado a la ventana de StorePro; el de *Imprimir* es el del sistema operativo.

---

## 5. Siguientes pasos recomendados

### Fase 5 — Empaquetado e instalación

- **Instalador `.dmg` para macOS** con `jpackage` (incluido en el JDK 25): la app lleva su propio Java y JavaFX, se arrastra a *Aplicaciones* y se abre con doble clic, sin IntelliJ.
  - Ícono de la app (`.icns`), nombre "StorePro POS" y versión.
  - Firma con un *Developer ID* y notarización de Apple para que macOS no la bloquee.
  - `config.properties` fuera del paquete (por ejemplo en `~/Library/Application Support/StorePro`), para editarlo sin reinstalar.
- **Instalador `.msi`/`.exe` para Windows** con el mismo `jpackage`.
- **Script de compilación** (o migración a Maven/Gradle) para generar los instaladores con un solo comando.
- **Respaldo de la base de datos**: botón o tarea diaria con `mysqldump` y restauración guiada.

### Mejoras futuras

- **Comprobantes electrónicos SUNAT** (boleta y factura) mediante un proveedor OSE/PSE, con serie y correlativo oficiales.
- **Impresión directa ESC/POS** (sin diálogo, con apertura del cajón de dinero y corte de papel).
- **Impresión automática** al cobrar, configurable.
- **Productos sin código de barras y venta por peso** (decisión abierta en `PRODUCT.md`): códigos internos o accesos rápidos en Caja y cantidades en kg.
- **Medios de pago** (efectivo, Yape/Plin, tarjeta) registrados por venta y desglosados en el cierre de caja.
- **Apertura y cierre de turno** con monto inicial de caja y arqueo (efectivo contado vs. esperado).
- **Exportación a PDF** del cierre de caja y del historial.
- **Pruebas automatizadas** de los servicios (JUnit) ejecutadas antes de cada versión.
