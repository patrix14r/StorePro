#!/usr/bin/env bash
# =====================================================================
#  StorePro POS — Batería de pruebas de seguridad (sin JUnit)
# ---------------------------------------------------------------------
#  Uso (desde cualquier carpeta):
#    JAVAFX_LIB=/ruta/javafx-sdk-26.0.2/lib \
#    MYSQL_JAR=/ruta/mysql-connector-j-9.3.0.jar \
#    ./scripts/ejecutar-pruebas.sh        # pruebas sin base de datos
#    ./scripts/ejecutar-pruebas.sh bd     # + pruebas contra MySQL (253 en total)
#
#  Requisitos:
#    - JDK 25. Si JAVA_HOME no está definido se usa /usr/libexec/java_home -v 25
#      (macOS) o el javac del PATH.
#    - JAVAFX_LIB: carpeta con los .jar de JavaFX (el "lib" del SDK, no los jmods).
#    - MYSQL_JAR: mysql-connector-j-9.x.jar.
#    - Solo para "bd": cliente mysql en el PATH y test/config-pruebas.properties
#      (copia de test/config-pruebas.properties.example con db.password).
#
#  El modo "bd" RECREA la base storepro_audit_test desde database/storepro.sql.
#  Nunca toca storepro_db: el script y las pruebas verifican el nombre de la base.
#  Salida: build/pruebas/ (ignorado en Git). Código de salida 0 = todas OK.
# =====================================================================
set -euo pipefail

MODO="${1:-}"
case "$MODO" in
    ""|bd) ;;
    *) echo "Modo no válido: $MODO (use nada o bd)" >&2; exit 2 ;;
esac

RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
BD_PRUEBAS="storepro_audit_test"
CONFIG="$RAIZ/test/config-pruebas.properties"

fallar() { echo "ERROR: $*" >&2; exit 1; }

if [[ -z "${JAVA_HOME:-}" ]]; then
    if [[ -x /usr/libexec/java_home ]]; then
        JAVA_HOME="$(/usr/libexec/java_home -v 25 2>/dev/null)" || fallar "No se encontró un JDK 25. Defina JAVA_HOME."
    else
        JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")" || fallar "No se encontró javac. Defina JAVA_HOME."
    fi
fi
[[ -x "$JAVA_HOME/bin/javac" ]] || fallar "Falta javac en $JAVA_HOME/bin (se necesita un JDK 25)."
[[ -n "${JAVAFX_LIB:-}" && -d "$JAVAFX_LIB" ]] || fallar "Defina JAVAFX_LIB con la carpeta lib del JavaFX SDK."
[[ -n "${MYSQL_JAR:-}" && -f "$MYSQL_JAR" ]] || fallar "Defina MYSQL_JAR con la ruta de mysql-connector-j-*.jar."
[[ -f "$CONFIG" ]] || fallar "Falta $CONFIG. Cópielo de test/config-pruebas.properties.example y complete db.password."

leer() { grep -E "^$1=" "$CONFIG" | head -1 | cut -d= -f2-; }
URL="$(leer db.url)"
[[ "$URL" == *"/$BD_PRUEBAS?"* || "$URL" == *"/$BD_PRUEBAS" ]] \
    || fallar "db.url de $CONFIG debe apuntar a $BD_PRUEBAS (las pruebas nunca corren en storepro_db)."

SALIDA="$RAIZ/build/pruebas"
rm -rf "$SALIDA"
mkdir -p "$SALIDA/app" "$SALIDA/test" "$SALIDA/tmp"
CP_LIBS="$JAVAFX_LIB/*:$MYSQL_JAR"

echo "==> Compilando la aplicación (-Xlint:all -Werror)"
find "$RAIZ/src" -name '*.java' -print | sed 's/.*/"&"/' > "$SALIDA/fuentes-app.txt"
"$JAVA_HOME/bin/javac" -Xlint:all -Werror -encoding UTF-8 -cp "$CP_LIBS" -d "$SALIDA/app" @"$SALIDA/fuentes-app.txt"

echo "==> Compilando las pruebas"
find "$RAIZ/test" -name '*.java' -print | sed 's/.*/"&"/' > "$SALIDA/fuentes-test.txt"
"$JAVA_HOME/bin/javac" -Xlint:all -Werror -encoding UTF-8 -cp "$SALIDA/app:$CP_LIBS" -d "$SALIDA/test" @"$SALIDA/fuentes-test.txt"

if [[ "$MODO" == "bd" ]]; then
    command -v mysql >/dev/null || fallar "El modo bd necesita el cliente mysql en el PATH."
    HOST="$(sed -E 's#^jdbc:mysql://([^:/?]+).*#\1#' <<< "$URL")"
    PUERTO="$(sed -nE 's#^jdbc:mysql://[^:/?]+:([0-9]+).*#\1#p' <<< "$URL")"
    echo "==> Recreando $BD_PRUEBAS en $HOST:${PUERTO:-3306} desde database/storepro.sql"
    sed "s/storepro_db/$BD_PRUEBAS/g" "$RAIZ/database/storepro.sql" > "$SALIDA/$BD_PRUEBAS.sql"
    if grep -q "storepro_db" "$SALIDA/$BD_PRUEBAS.sql"; then
        fallar "El script de prueba aún menciona storepro_db."
    fi
    MYSQL_PWD="$(leer db.password)" mysql -h "$HOST" -P "${PUERTO:-3306}" -u "$(leer db.user)" < "$SALIDA/$BD_PRUEBAS.sql"
fi

echo "==> Ejecutando pruebas"
# Se ejecuta desde la raíz: una prueba revisa src/ en busca de rutas con separadores fijos.
cd "$RAIZ"
"$JAVA_HOME/bin/java" -Dstorepro.config="$CONFIG" \
    -cp "$SALIDA/test:$SALIDA/app:$RAIZ/src/resources:$CP_LIBS" \
    com.storepro.Pruebas "$SALIDA/tmp" $MODO
