---
name: StorePro POS
description: Punto de venta de escritorio (JavaFX) para la bodega peruana, con tema claro y oscuro en tiempo real.
colors:
  canvas-light: "#F5F5F7"
  sidebar-light: "#FFFFFF"
  surface-light: "#FFFFFF"
  surface-sunken-light: "#F7F7F9"
  hover-light: "#EFEFF3"
  hairline-light: "#E4E4E9"
  hairline-strong-light: "#D1D1D8"
  ink-light: "#1D1D1F"
  ink-secondary-light: "#5E5E63"
  ink-tertiary-light: "#737378"
  canvas-dark: "#0F0F13"
  sidebar-dark: "#141418"
  surface-dark: "#19191E"
  surface-sunken-dark: "#1F1F25"
  hover-dark: "#26262D"
  hairline-dark: "#2B2B33"
  hairline-strong-dark: "#3B3B45"
  ink-dark: "#F2F2F5"
  ink-secondary-dark: "#A1A1AA"
  ink-tertiary-dark: "#8C8C96"
  indigo: "#4F46E5"
  indigo-hover: "#4338CA"
  indigo-text-light: "#4338CA"
  indigo-wash-light: "#EEEDFC"
  indigo-ring-light: "#D4D1FA"
  indigo-night: "#6359F0"
  indigo-text-dark: "#A9A4FF"
  indigo-wash-dark: "#25233F"
  indigo-ring-dark: "#3C3873"
  cobro-green: "#15803D"
  cobro-green-hover: "#166534"
  stock-amber: "#F59E0B"
  stock-amber-text-light: "#9A5A06"
  stock-amber-wash-light: "#FDF3E2"
  stock-amber-text-dark: "#FBBF24"
  stock-amber-wash-dark: "#2B2312"
  agotado-red: "#DC2626"
  agotado-red-text-light: "#B91C1C"
  agotado-red-wash-light: "#FDECEC"
  agotado-red-text-dark: "#F87171"
  agotado-red-wash-dark: "#2E1719"
typography:
  hero:
    fontFamily: "System (SF Pro en macOS, Segoe UI en Windows)"
    fontSize: "38px"
    fontWeight: 700
    lineHeight: 1.1
  page-title:
    fontFamily: "System"
    fontSize: "22px"
    fontWeight: 700
    lineHeight: 1.2
  total:
    fontFamily: "System"
    fontSize: "28px"
    fontWeight: 700
    lineHeight: 1.1
  card-title:
    fontFamily: "System"
    fontSize: "15px"
    fontWeight: 700
    lineHeight: 1.3
  nav:
    fontFamily: "System"
    fontSize: "13.5px"
    fontWeight: 400
    lineHeight: 1.3
  body:
    fontFamily: "System"
    fontSize: "13px"
    fontWeight: 400
    lineHeight: 1.4
  label:
    fontFamily: "System"
    fontSize: "12px"
    fontWeight: 700
    lineHeight: 1.3
  caption:
    fontFamily: "System"
    fontSize: "11.5px"
    fontWeight: 400
    lineHeight: 1.3
rounded:
  keycap: "5px"
  control: "8px"
  segment: "9px"
  panel: "10px"
  card: "12px"
  dialog: "16px"
  pill: "999px"
spacing:
  xxs: "4px"
  xs: "8px"
  sm: "12px"
  md: "14px"
  lg: "20px"
  xl: "28px"
components:
  button-primary:
    backgroundColor: "{colors.indigo}"
    textColor: "#FFFFFF"
    rounded: "{rounded.control}"
    padding: "9px 16px"
  button-primary-hover:
    backgroundColor: "{colors.indigo-hover}"
  button-cobrar:
    backgroundColor: "{colors.cobro-green}"
    textColor: "#FFFFFF"
    rounded: "{rounded.panel}"
    padding: "15px 20px"
  button-cobrar-hover:
    backgroundColor: "{colors.cobro-green-hover}"
  button-secondary:
    backgroundColor: "{colors.surface-light}"
    textColor: "{colors.ink-light}"
    rounded: "{rounded.control}"
    padding: "9px 16px"
  nav-item:
    textColor: "{colors.ink-secondary-light}"
    rounded: "{rounded.control}"
    padding: "8px 10px"
  nav-item-active:
    backgroundColor: "{colors.indigo-wash-light}"
    textColor: "{colors.indigo-text-light}"
  card:
    backgroundColor: "{colors.surface-light}"
    rounded: "{rounded.card}"
    padding: "20px"
  input:
    backgroundColor: "{colors.surface-light}"
    textColor: "{colors.ink-light}"
    rounded: "{rounded.control}"
    padding: "8px 12px"
  input-caja:
    backgroundColor: "{colors.surface-light}"
    rounded: "{rounded.panel}"
    padding: "13px 14px 13px 44px"
  badge-stock-bajo:
    backgroundColor: "{colors.stock-amber-wash-light}"
    textColor: "{colors.stock-amber-text-light}"
    rounded: "{rounded.pill}"
    padding: "3px 10px"
  badge-agotado:
    backgroundColor: "{colors.agotado-red-wash-light}"
    textColor: "{colors.agotado-red-text-light}"
    rounded: "{rounded.pill}"
    padding: "3px 10px"
---

# Design System: StorePro POS

## Overview

**Creative North Star: "El mostrador ordenado"**

StorePro se usa de pie, detrás del mostrador de una bodega, con clientes esperando y luz de tienda variable: de día, luz fluorescente fuerte; de noche, una sola lámpara. Por eso hay dos temas con el mismo rango de jerarquía. En **Modo Claro**, el lienzo es gris macOS (#F5F5F7), con tarjetas blancas y bordes de un píxel, como SwiftUI. En **Modo Oscuro**, el lienzo es casi negro y neutro, sin brillo ni neón; la referencia son Workly (sidebar) y Blanted (panel). Se cambia en tiempo real desde el sidebar y la preferencia se guarda.

La interfaz desaparece detrás de la tarea. Cada pantalla tiene una sola acción que se nota de inmediato. En Caja es **Cobrar**, en el único verde sólido de la aplicación. En el Panel es el monto de **Ventas de hoy**, a 38 px. Todo lo demás se mantiene en tinta neutra. El índigo marca dónde estás (navegación activa, barra de hoy, foco) y nunca decora.

Rechazos confirmados: nada de "look de IA". Cero emojis o caracteres Unicode como íconos, sin degradados en botones ni logos, sin texto con degradado, sin vidrio ni blur decorativo, sin halos de color sin desplazamiento y sin barras laterales de color en tarjetas o filas.

**Key Characteristics:**
- Dos temas completos sobre los mismos tokens `-sp-*`; ningún componente lleva un hex propio.
- Íconos lineales de trazo uniforme (2 px en cuadrícula de 24) definidos en `controller/Iconos.java`.
- Tipografía del sistema, una sola familia; la jerarquía sale del tamaño y del peso.
- Un acento (índigo) para ubicación y foco; verde reservado al cobro; ámbar y rojo solo para el estado del stock.
- Teclado primero en Caja: el buscador toma el foco, Enter agrega, F2 busca y F9 cobra.

## Colors

Paleta restringida: neutros fríos, un acento índigo y tres colores semánticos, cada uno con un solo trabajo.

### Primary
- **Índigo de ubicación** (#4F46E5 claro / #6359F0 oscuro): botones primarios, ítem activo del sidebar (sobre el lavado #EEEDFC / #25233F con borde #D4D1FA / #3C3873), barra de "Hoy" y anillo de foco. Como texto se usa la variante legible: #4338CA en claro y #A9A4FF en oscuro.

### Secondary
- **Verde de cobro** (#15803D, hover #166534): solo para el cobro y la confirmación de compra (`btn-success`). Texto blanco con contraste 5.0:1. No se usa en ningún otro sitio.

### Tertiary
- **Ámbar de stock bajo** (#F59E0B en gráficos; texto #9A5A06 / #FBBF24; lavado #FDF3E2 / #2B2312): filas, badges y alertas con stock entre 1 y el umbral.
- **Rojo de agotado** (#DC2626; texto #B91C1C / #F87171; lavado #FDECEC / #2E1719): stock 0, errores y acciones destructivas.

### Neutral
- **Lienzo** (#F5F5F7 / #0F0F13): fondo del área de contenido y del login.
- **Superficie** (#FFFFFF / #19191E): tarjetas, tablas, campos y diálogos.
- **Superficie hundida** (#F7F7F9 / #1F1F25): cabeceras de tabla, buscador, caja de total y tarjeta de perfil.
- **Línea fina** (#E4E4E9 / #2B2B33) y **línea marcada** (#D1D1D8 / #3B3B45): bordes de tarjetas y bordes de controles.
- **Tinta** (#1D1D1F / #F2F2F5), **tinta secundaria** (#5E5E63 / #A1A1AA) y **terciaria** (#737378 / #8C8C96, mínimo 4.5:1 sobre superficie).

### Named Rules
**The Token Only Rule.** Ninguna regla de componente en `storepro.css` lleva un hex. Todo color es un token `-sp-*` definido dos veces: en `.root, .dialog-pane` (claro) y en `.tema-oscuro` (oscuro). Un color nuevo sin su par oscuro es un defecto.

**The One Green Rule.** El verde sólido significa "cobrar o confirmar dinero". Si aparece en otra acción, se cambia a primario o secundario.

**The Stock Speaks Rule.** El ámbar y el rojo solo hablan del inventario (y el rojo, además, de errores y acciones destructivas). Nunca son decoración ni categorías de gráfico.

## Typography

**Fuente única:** la del sistema (`-fx-font-family: "System"`), que es SF Pro en macOS y Segoe UI en Windows. Es nítida en pantallas de baja resolución (1366×768) y no requiere empaquetar fuentes.

### Hierarchy
- **Hero** (700, 38 px): solo el monto de Ventas de hoy.
- **Total** (700, 28 px): el total del ticket en Caja y Compras.
- **Page title** (700, 22 px): título de cada vista en la barra superior, con subtítulo de 13 px en tinta secundaria.
- **Card title** (700, 15 px): título de cada tarjeta.
- **Nav** (400, 13.5 px; 700 si está activo): ítems del sidebar.
- **Body** (400, 13 px): celdas de tabla, textos y leyendas.
- **Label** (700, 12 px): etiquetas de campo y cabeceras de tabla (11.5 px).
- **Caption** (400, 11.5 px): textos secundarios de filas, roles y pistas.

**The Two Steps Rule.** Entre dos niveles adyacentes cambian el tamaño o el peso, nunca solo el color. Sin tracking negativo forzado ni mayúsculas sostenidas en títulos.

## Layout

- **Shell:** `BorderPane` con un sidebar fijo de 240 px y un contenido con márgenes de 28 px a los lados y 24 px abajo. La barra superior lleva el título, el subtítulo y la fecha en una píldora.
- **Ancho máximo:** la barra superior y la vista miden como máximo 1440 px y se centran sobre el lienzo. En pantalla completa o en monitores grandes nada se estira de borde a borde.
- **Ritmo:** separación de 20 px entre tarjetas, 12 a 18 px dentro de cada tarjeta y padding de 20 px en las tarjetas. Hay más espacio sobre un título que debajo.
- **Panel principal:** columna principal flexible con la tarjeta de Ventas de hoy (monto, tres datos de apoyo y barras de 7 días) y la tarjeta de Estado del inventario (dona, leyenda y valor del inventario). A la derecha, una columna de 320 a 360 px con **Alertas de stock** (acceso a Compras e Inventario) y **Últimas ventas**. Las listas de la derecha se desplazan, así que la columna nunca empuja el layout.
- **Proporciones del panel:** el panel no pasa de 720 px de alto y se alinea arriba. Las barras de 7 días miden entre 110 y 240 px; el aire sobrante va encima del título del gráfico, nunca dentro de las barras. Alertas de stock toma su altura natural (la lista mide lo que su contenido, hasta unas 5 filas, y luego se desplaza), así que los botones quedan pegados a la última alerta; Últimas ventas ocupa el resto de la columna.
- **Caja:** el catálogo flexible queda a la izquierda, con el buscador grande arriba; el ticket queda a la derecha (390 a 460 px) con cliente, ingreso manual por ID, carrito, total y Cobrar al pie.
- **Resolución objetivo:** todo debe caber sin desbordarse en 1366×768 (ventana mínima de 1150×720).

## Elevation & Depth

Profundidad tonal: el lienzo queda detrás, las superficies adelante y las líneas finas separan. Solo hay sombras ambientales mínimas.

**Shadow Vocabulary**
- `dropshadow(gaussian, -sp-shadow, 10, 0, 0, 2)`: tarjetas (`-sp-shadow` es rgba(0,0,0,.05) en claro y .35 en oscuro).
- `dropshadow(gaussian, -sp-shadow, 30, 0, 0, 8)`: tarjeta de login.
- `dropshadow(three-pass-box, -sp-focus, 4, 1, 0, 0)`: anillo de foco de teclado en botones y campos. Es la única sombra de color permitida, porque comunica estado.

**The Flat Inside Rule.** Nada dentro de una tarjeta lleva sombra propia. No hay tarjetas anidadas: dentro de una tarjeta se agrupa con superficie hundida o con línea fina.

## Shapes

Esquinas suaves y consistentes: 12 px en tarjetas, 10 px en tablas, la caja de total y el buscador de Caja, 8 px en botones, campos y navegación, 9 px en el control segmentado y el buscador del sidebar, y 999 px en badges, chips y la fecha. Las barras del gráfico tienen las esquinas superiores de 8 px y las inferiores de 4 px. Los bordes son siempre de 1 px y completos, nunca de un solo lado.

## Components

**Sidebar (inspirado en Workly).** Lleva la marca (logo índigo de 34 px con ícono lineal blanco), el buscador rápido sobre superficie hundida (Enter abre Inventario filtrado; ⌘K o Ctrl K lo enfoca; Esc lo limpia) y la navegación en dos secciones (General: Panel, Inventario, Caja; Administración: Compras, Proveedores, Clientes, Mantenimiento, Empleados, oculta para el Cajero). Con ocho ítems el sidebar entra completo en la ventana mínima (720 px de alto): no se agregan más ítems sin compactar o agrupar. El ítem activo tiene lavado índigo, borde índigo fino, texto e ícono índigo y peso 700. Abajo están el selector de tema y la tarjeta de perfil. Los íconos van dentro de una caja fija de 20 px para que los textos queden alineados.

**Secciones de una vista.** Cuando una vista agrupa varias tareas (Mantenimiento: Productos, Categorías, Historial de ventas; Proveedores: catálogo y consulta por producto) se usa el mismo control segmentado del selector de tema con la clase `secciones`: tamaño de contenido, 13 px, y el segmento activo sube a la superficie sin cambiar el peso del texto.

**Formularios CRUD.** Lista a la izquierda (tarjeta flexible con buscador y conteo) y formulario a la derecha (360 a 400 px). En la cabecera de la lista, "Nuevo …" en botón secundario con ícono `MAS`; al pie del formulario, "Eliminar" fantasma-peligro a la izquierda (solo en modo edición) y la acción principal en primario a la derecha ("Registrar …" o "Guardar cambios"). Las reglas que bloquean una acción (registro protegido, con productos o con historial) se explican con `hint-warn` y deshabilitan el botón; las pistas de formato en vivo usan `hint` / `hint-error`.

**Selector de tema.** Control segmentado Claro/Oscuro con íconos de sol y luna. El segmento activo sube a la superficie con una sombra mínima. Siempre hay uno marcado y el cambio aplica a todas las ventanas abiertas, incluidos diálogos y popups.

**Tarjeta de perfil.** Superficie hundida con avatar de iniciales (lavado índigo), nombre en 700, rol (Administrador o Cajero) y el botón de contorno "Cerrar sesión", que pasa a lavado rojo en hover.

**Buttons.** Primario índigo; secundario de superficie con borde marcado; fantasma-peligro con texto rojo; **Cobrar** en verde de 17 px con la tecla F9 invertida a la derecha. Estados: hover más oscuro, pressed más oscuro aún, disabled al 45 % y foco con anillo índigo.

**Inputs.** Superficie con borde marcado de 1 px y radio de 8 px. En foco, borde índigo más anillo. En error (`input-error`), borde rojo con lavado rojo. El buscador de Caja (`input-xl`) mide 16 px, tiene el ícono de código de barras a la izquierda y la tecla F2 a la derecha.

**Tables.** Sin cebra. Cabecera hundida con etiquetas de 11.5 px en 700, filas de 38 px con línea fina, hover tenue y selección en lavado índigo con tinta normal. Las filas de stock bajo usan lavado ámbar y las de agotado lavado rojo (`TablaUtil.resaltarStockBajo`).

**Gráfico de barras (Panel).** Siete columnas (Sáb… Hoy). Las barras históricas son lavado índigo y la de hoy es índigo sólido, con etiqueta en 700. El tooltip muestra día, monto y número de ventas, y el total de la semana aparece arriba a la derecha.

**Dona de inventario.** Pista neutra con tres tramos (Disponible en índigo, Stock bajo en ámbar y Agotado en rojo), extremos planos y 3° de separación. En el centro, el total de productos.

**Listas del panel.** Filas con ícono en un cuadrado redondeado, título en 700, subtítulo en caption y dato a la derecha (badge de stock o monto con hora). Cuando no hay datos se muestra un estado vacío con ícono y texto que explica qué aparecerá ahí.

**Badges y chips.** Píldoras de 11 a 12 px en 700 sobre lavado del color semántico, con texto en la variante legible.

**Filtros de Inventario.** Tres filtros que se combinan (Y): el buscador de texto, las pastillas de categoría (`filtro-pill`: "Todas", cada categoría de la BD y "Sin categoría" si hace falta; una sola activa, en lavado índigo con borde índigo fino) y los badges Stock bajo / Agotado (`filtro-stock`), que también son la leyenda de colores de las filas. Al pulsarlos se marcan con un borde completo de su color semántico; si se marcan los dos, se muestran ambos estados. Ningún filtro cambia el peso del texto, para que nada salte. La tabla no muestra el ID: el usuario ve Código, Producto, Categoría, Precio venta y Stock.

## Do's and Don'ts

### Do:
- **Do** usar solo tokens `-sp-*` y definir todo token nuevo en el bloque claro y en el oscuro.
- **Do** dibujar los íconos con `Iconos` (trazo 2 px, cuadrícula de 24, `-fx-fill: transparent`) y la clase `icono`, más `icono-sm` donde haga falta.
- **Do** reservar el verde (#15803D) para cobrar o confirmar dinero y el índigo (#4F46E5 / #6359F0) para ubicación, primario y foco.
- **Do** registrar cada vista nueva con `Tema` a través del shell; los diálogos de `AlertaUtil` heredan el tema solos.
- **Do** verificar cada pantalla en 1366×768 y en ambos temas antes de darla por terminada.
- **Do** mantener Caja operable solo con teclado: foco en el buscador, Enter agrega, F2 busca y F9 cobra.

### Don't:
- **Don't** usar emojis, caracteres Unicode ni texto como "+" en lugar de íconos.
- **Don't** usar degradados en botones, logos o texto, ni vidrio o blur decorativo.
- **Don't** poner bordes de color de un solo lado en tarjetas, filas o ítems de navegación; usa lavado más borde completo.
- **Don't** anidar tarjetas ni dar sombra a elementos dentro de una tarjeta.
- **Don't** escribir `setStyle(...)` con colores en controladores; los colores viven en `storepro.css`.
- **Don't** elegir el tema por categoría: el usuario lo decide desde el sidebar y la preferencia se recuerda.
