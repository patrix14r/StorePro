# Product

<!-- impeccable:product-schema 1 -->

## Platform

desktop

<!-- No es ninguno de los valores del esquema (web / ios / android / adaptive): es una app de escritorio JavaFX 26 (FXML + CSS) que no corre en navegador. Las herramientas web (shot, live) no aplican; la verificación visual se hace ejecutando la app. -->

## Users

- **Dueño de una bodega o minimarket real en Perú** (rol `Administrador`): gestiona catálogo, compras a proveedores, empleados y anulaciones. Quiere saber qué falta, a quién comprarlo y que nadie altere datos sin permiso.
- **Cajero** (rol `Cajero`): cobra en el mostrador, normalmente con clientes esperando. Solo accede a Inventario y Caja.
- Ambos pueden tener **poca práctica digital**, a veces con edad avanzada: necesitan textos claros, letra legible y pocos pasos.

## Product Purpose

Punto de venta de escritorio para un negocio pequeño: inventario, venta con control de stock en tiempo real, compras a proveedores, historial y anulación de ventas, y administración de empleados por roles.

El éxito se mide así:
1. **Stock y reposición bajo control:** el dueño ve qué está bajo o agotado y qué proveedores venden cada producto, con su precio referencial.
2. **Control y seguridad para el dueño:** roles aplicados en la UI y en los servicios, cuentas críticas protegidas, anulaciones que devuelven stock dentro de una transacción y un cajero que no puede saltarse las reglas.
3. **Ingeniería que se nota:** arquitectura en capas, transacciones ACID y validación en tres niveles (UI, Service y MySQL). El proyecto también sirve como carta de presentación técnica.

## Positioning

Es un POS pensado para la bodega peruana: soles (`S/`), DNI de 8 dígitos y RUC de 11, cliente "Público General" por defecto y relación N:M entre proveedores y productos con precio referencial. Su integridad no depende de la buena fe del usuario: el stock se descuenta de forma atómica (`UPDATE … WHERE stock >= ?`), así que dos cajas no pueden vender la misma unidad, y las reglas se repiten en la base de datos.

## Operating Context

- Laptop o PC modesta, con teclado y mouse y sin pantalla táctil. Hay que asumir resoluciones bajas, del orden de 1366×768.
- **Lector de código de barras** en Caja: el cobro de productos con código debe poder hacerse casi solo con escáner y teclado.
- Hay **productos con código de barras y productos sin él** (por ejemplo, frutas), y ambos se venden en el mismo mostrador.
- Base de datos MySQL local. Credenciales en `config.properties`.
- Rutina diaria: abrir sesión, cobrar con cola de clientes, revisar alertas de stock bajo y registrar compras a proveedores.

## Capabilities and Constraints

- Módulos: Panel principal (métricas y productos por reponer), Inventario, Caja, Compras, Proveedores (CRUD y catálogo con precio referencial), Clientes (CRUD con DNI o RUC), Mantenimiento (productos, categorías e historial con anulación) y Empleados. El Cajero solo accede a Inventario y Caja; el resto es para Administrador.
- Las reglas de negocio estrictas están en `CLAUDE.md` y no se rompen: cantidades y precios > 0, stock >= 0, una venta nunca supera el stock, Administrador principal (`id = 1`) protegido y contraseñas con PBKDF2.
- Toda la interfaz, los identificadores y los mensajes están en **español**.
- Stack fijo: Java 25, JavaFX 26 y MySQL 8 vía JDBC, sin Maven ni Gradle.
- **Decisión abierta: productos sin código de barras y venta por peso.** Hoy `productos.codigo_barras` es `NOT NULL UNIQUE` y `stock`/`cantidad` son enteros. Falta decidir cómo se identifican en Caja los productos sin código (por ejemplo, códigos internos, búsqueda por nombre o accesos rápidos) y si alguno se vende por peso (kg). Esto afecta al esquema, a las validaciones y al flujo de Caja.

## Brand Commitments

- Nombre: **StorePro POS**.
- Voz: español claro y directo, con mensajes de error comprensibles para alguien no técnico (`NegocioException` lleva mensajes pensados para el usuario).
- Formato de dinero: `S/ 1,234.50`.

## Evidence on Hand

- Capturas de pantalla reales en `docs/screenshots/`: login, dashboard, inventario, caja, compras, mantenimiento, empleados y vista de cajero.
- Datos de prueba en `database/storepro.sql`: productos peruanos reales (Gloria, Costeño, Cartavio, San Jorge, Casino), DNIs de ejemplo y usuarios `admin` y `frank`.
- No hay testimonios, métricas de uso ni clientes publicables. No inventarlos.

## Product Principles

1. **La integridad del stock no se negocia:** ninguna mejora de UX puede abrir la puerta a vender lo que no existe.
2. **El dueño tiene el control:** cualquier acción sensible pasa por el rol y queda protegida en la UI y en el servicio.
3. **Claro antes que ingenioso:** cada pantalla tiene que poder usarla un cajero con poca práctica digital, sin capacitación.
4. **El teclado y el escáner primero en Caja:** cobrar no debería obligar a usar el mouse.
5. **Ingeniería visible y honesta:** capas limpias, transacciones y validaciones reales, no decorativas.

## Accessibility & Inclusion

- Usuarios con poca práctica digital y posiblemente mayores: tipografía legible, contraste alto, etiquetas explícitas y flujos cortos.
- Operación completa por teclado en los flujos críticos (Caja, búsqueda y cobro).
