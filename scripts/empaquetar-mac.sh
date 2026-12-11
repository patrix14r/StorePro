#!/usr/bin/env bash
# =====================================================================
#  StorePro POS — Instalador para macOS (.dmg) con jpackage
# ---------------------------------------------------------------------
#  Uso:
#    JAVAFX_JMODS=/ruta/javafx-jmods-26.0.2 \
#    MYSQL_JAR=/ruta/mysql-connector-j-9.3.0.jar \
#    ./scripts/empaquetar-mac.sh [dmg|pkg|app-image]
#
#  Requisitos:
#    - JDK 25 (Temurin) con jpackage. Si JAVA_HOME no está definido se usa
#      /usr/libexec/java_home -v 25.
#    - JavaFX jmods para macOS de la MISMA arquitectura que el JDK
#      (osx-aarch64 en Apple Silicon, osx-x64 en Intel): https://gluonhq.com/products/javafx/
#    - mysql-connector-j-9.x.jar: https://dev.mysql.com/downloads/connector/j/
#
#  Ícono: src/resources/images/storepro.icns (se pasa a jpackage con --icon).
#
#  Variables opcionales:
#    STOREPRO_VERSION    versión del instalador (por defecto 1.0.0)
#    MAC_SIGN_IDENTITY   "Developer ID Application: Nombre (TEAMID)" para firmar
#
#  Resultado: dist/StorePro POS-<versión>.dmg (o .pkg / .app)
#  La app lleva su propio Java y JavaFX: el equipo de destino no necesita instalarlos.
# =====================================================================
set -euo pipefail

TIPO="${1:-dmg}"
case "$TIPO" in
    dmg|pkg|app-image) ;;
    *) echo "Tipo no válido: $TIPO (use dmg, pkg o app-image)" >&2; exit 2 ;;
esac

RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
VERSION="${STOREPRO_VERSION:-1.0.0}"
NOMBRE="StorePro POS"
CLASE_PRINCIPAL="com.storepro.MainLauncher"
# Módulos del runtime: JavaFX + lo que usan JDBC/MySQL, Preferences (tema), impresión
# y los datos de idioma (calendarios en español y separador CSV según la región).
MODULOS="javafx.controls,javafx.fxml,java.sql,java.naming,java.desktop,java.prefs,java.management,java.logging,java.xml,java.scripting,jdk.unsupported,jdk.localedata,jdk.charsets"

fallar() { echo "ERROR: $*" >&2; exit 1; }

if [[ "$(uname -s)" != "Darwin" ]]; then
    fallar "Este script genera el instalador de macOS y debe ejecutarse en una Mac."
fi

if [[ -z "${JAVA_HOME:-}" ]]; then
    JAVA_HOME="$(/usr/libexec/java_home -v 25 2>/dev/null)" || fallar "No se encontró un JDK 25. Instale Temurin 25 o defina JAVA_HOME."
fi
for herramienta in javac jar jpackage; do
    [[ -x "$JAVA_HOME/bin/$herramienta" ]] || fallar "Falta $herramienta en $JAVA_HOME/bin (se necesita un JDK completo, no un JRE)."
done
[[ -n "${JAVAFX_JMODS:-}" ]] || fallar "Defina JAVAFX_JMODS con la carpeta de los JavaFX jmods (contiene javafx.controls.jmod)."
[[ -f "$JAVAFX_JMODS/javafx.controls.jmod" ]] || fallar "No se encontró javafx.controls.jmod en: $JAVAFX_JMODS"
[[ -n "${MYSQL_JAR:-}" && -f "$MYSQL_JAR" ]] || fallar "Defina MYSQL_JAR con la ruta del archivo mysql-connector-j-*.jar."

# Ícono del .app/.dmg (formato .icns). Sin él jpackage usa el ícono genérico de Java.
ICONO="$RAIZ/src/resources/images/storepro.icns"
if [[ ! -f "$ICONO" ]]; then
    echo "AVISO: no se encontró $ICONO; el instalador usará el ícono genérico de Java." >&2
fi

BUILD="$RAIZ/build"
DIST="$RAIZ/dist"
echo "==> Limpiando $BUILD"
rm -rf "$BUILD"
mkdir -p "$BUILD/classes" "$BUILD/input" "$DIST"

echo "==> Compilando (Java 25, UTF-8)"
# Lista de fuentes entre comillas: soporta rutas con espacios o tildes.
find "$RAIZ/src" -name '*.java' -print | sed 's/.*/"&"/' > "$BUILD/fuentes.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 --release 25 -Xlint:all \
    --module-path "$JAVAFX_JMODS" --add-modules javafx.controls,javafx.fxml \
    -cp "$MYSQL_JAR" -d "$BUILD/classes" @"$BUILD/fuentes.txt"

echo "==> Copiando recursos (FXML, CSS) y la plantilla de configuración"
cp -R "$RAIZ/src/resources/." "$BUILD/classes/"
# Los íconos de instalador (.icns/.ico) solo los usa jpackage: no van dentro del jar.
rm -f "$BUILD/classes/images/"*.icns "$BUILD/classes/images/"*.ico
# Solo la plantilla: config.properties (con credenciales reales) NUNCA entra al instalador.
cp "$RAIZ/config.properties.example" "$BUILD/classes/config.properties.example"
[[ ! -e "$BUILD/classes/config.properties" ]] || fallar "config.properties no debe empaquetarse."

echo "==> Creando storepro.jar"
"$JAVA_HOME/bin/jar" --create --file "$BUILD/input/storepro.jar" \
    --main-class "$CLASE_PRINCIPAL" -C "$BUILD/classes" .
cp "$MYSQL_JAR" "$BUILD/input/"

ARGS=(
    --type "$TIPO"
    --name "$NOMBRE"
    --app-version "$VERSION"
    --vendor "StorePro"
    --description "Punto de venta para bodegas y minimarkets"
    --input "$BUILD/input"
    --main-jar storepro.jar
    --main-class "$CLASE_PRINCIPAL"
    --module-path "$JAVAFX_JMODS"
    --add-modules "$MODULOS"
    --java-options "-Dfile.encoding=UTF-8"
    # JavaFX carga sus librerías nativas: se autoriza explícitamente (Java 25 lo exigirá).
    --java-options "--enable-native-access=javafx.graphics"
    --mac-package-identifier "pe.storepro.pos"
    --mac-package-name "StorePro POS"
    --dest "$DIST"
)
if [[ -f "$ICONO" ]]; then
    ARGS+=(--icon "$ICONO")
fi
if [[ -n "${MAC_SIGN_IDENTITY:-}" ]]; then
    ARGS+=(--mac-sign --mac-signing-key-user-name "$MAC_SIGN_IDENTITY")
fi

echo "==> Generando $TIPO con jpackage (puede tardar un par de minutos)"
rm -rf "$DIST/$NOMBRE.app" "$DIST/$NOMBRE-$VERSION.$TIPO"
"$JAVA_HOME/bin/jpackage" "${ARGS[@]}"

echo
echo "Listo. Archivos en $DIST:"
ls -1 "$DIST"
echo
echo "La configuración de la app instalada va en:"
echo "  ~/Library/Application Support/StorePro/config.properties"
echo "(Al primer inicio sin configuración, StorePro deja ahí una plantilla para completar)."
