#!/usr/bin/env bash
# Firma un APK con la clave propia SIN perder a los usuarios que ya tienen la app.
#
# La app se firmó al principio con debug.keystore, cuya contraseña es pública. Android no
# deja actualizar una app con otra clave... salvo que el APK lleve una «cadena de rotación»
# (APK Signature Scheme v3) que diga «la clave antigua autoriza a esta nueva». Entonces
# Android 9 o superior conserva la app y sus datos al actualizar.
#
# Se firma con las dos claves: la antigua (para Android 8, que no entiende la cadena) y la
# nueva con la cadena. La clave antigua NO conserva el permiso de volver atrás, así que
# quien la tiene —es pública— no puede colar un APK sobre una instalación ya actualizada.
#
# Desde la 2.9 la app pide Android 10 o superior: todos entienden la cadena, así que
# apksigner ya no pone la firma v2 ni la clave antigua (sobran), solo la v3 con la cadena.
# Lo que se comprueba depende del minSdk del APK.
#
# Uso: firmar-con-rotacion.sh <apk de entrada> <apk de salida> <almacén nuevo>
# Variables: FIRMA_ALIAS, FIRMA_CLAVE_ALMACEN, FIRMA_CLAVE (las del almacén nuevo)
set -euo pipefail

entrada=$1
salida=$2
nuevo=$3
viejo=${ALMACEN_ANTIGUO:-debug.keystore}

sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}
herramientas=$(ls -d "$sdk"/build-tools/*/ | sort -V | tail -1)
apksigner=${herramientas}apksigner
# aapt2 lo escribe «minSdkVersion:'29'»; el aapt antiguo, «sdkVersion:'29'».
insignias=$("${herramientas}aapt2" dump badging "$entrada" 2>&1 || true)
minimo=$(echo "$insignias" | grep -oE "(minSdkVersion|sdkVersion):'[0-9]+'" | head -1 | grep -oE '[0-9]+' || true)
[ -n "$minimo" ] || { echo "No se pudo leer el minSdk del APK:"; echo "$insignias" | head -5; exit 1; }
echo "minSdk del APK: $minimo"

cadena=$(mktemp -u)
trap 'rm -f "$cadena"' EXIT

"$apksigner" rotate --out "$cadena" \
  --old-signer --ks "$viejo" --ks-pass pass:android --ks-key-alias androiddebugkey --key-pass pass:android \
  --new-signer --ks "$nuevo" --ks-pass env:FIRMA_CLAVE_ALMACEN --ks-key-alias "$FIRMA_ALIAS" --key-pass env:FIRMA_CLAVE

"$apksigner" sign --lineage "$cadena" --rotation-min-sdk-version 28 --out "$salida" \
  --ks "$viejo" --ks-pass pass:android --ks-key-alias androiddebugkey --key-pass pass:android \
  --next-signer \
  --ks "$nuevo" --ks-pass env:FIRMA_CLAVE_ALMACEN --ks-key-alias "$FIRMA_ALIAS" --key-pass env:FIRMA_CLAVE \
  "$entrada"

informe=$("$apksigner" verify --verbose --print-certs "$salida")
echo "$informe" | grep -E "^Verified|^Number of signers|certificate SHA-256 digest" || true
echo "$informe" | grep -q "Verified using v3 scheme (APK Signature Scheme v3): true" \
  || { echo "El APK no verifica con la firma v3 (la de la rotación)."; exit 1; }
if [ "$minimo" -lt 28 ]; then
  # Android 8 no entiende la v3: necesita la v2 con la clave antigua.
  echo "$informe" | grep -q "Verified using v2 scheme (APK Signature Scheme v2): true" \
    || { echo "El APK no verifica con la firma v2."; exit 1; }
fi
# Lo que importa: qué clave ve cada versión de Android. Si Android 9 o superior viera la
# antigua, la protección no serviría; si Android 8 viera la nueva, no podría actualizar.
huella() {
  keytool -list -keystore "$1" -storepass "$2" 2>/dev/null \
    | grep -oE '([0-9A-F]{2}:){31}[0-9A-F]{2}' | head -1 | tr -d ':' | tr 'A-F' 'a-f'
}
huella_vieja=$(huella "$viejo" android)
huella_nueva=$(huella "$nuevo" "$FIRMA_CLAVE_ALMACEN")
[ -n "$huella_vieja" ] && [ -n "$huella_nueva" ] && [ "$huella_vieja" != "$huella_nueva" ] \
  || { echo "No se pudieron leer las huellas de las dos claves."; exit 1; }

ve() {
  "$apksigner" verify --min-sdk-version "$1" --max-sdk-version "$1" --print-certs "$salida" \
    | sed -n 's/.*certificate SHA-256 digest: //p' | head -1
}
for sdk in 28 30 33 35; do
  [ "$sdk" -lt "$minimo" ] && continue
  [ "$(ve $sdk)" = "$huella_nueva" ] \
    || { echo "Android API $sdk no ve la clave nueva (ve: $(ve $sdk); nueva: $huella_nueva; antigua: $huella_vieja)."; exit 1; }
  echo "Android API $sdk: clave nueva"
done
if [ "$minimo" -lt 28 ]; then
  [ "$(ve "$minimo")" = "$huella_vieja" ] \
    || { echo "Android API $minimo no ve la clave antigua (ve: $(ve "$minimo"); antigua: $huella_vieja)."; exit 1; }
  echo "Android API $minimo (anterior a Android 9): clave antigua"
fi

# Sin la cadena, quien tiene instalada una versión firmada con la clave antigua no podría
# actualizar: Android vería otra firma y obligaría a desinstalar.
linaje=$("$apksigner" lineage --in "$salida" --print-certs)
echo "$linaje" | grep -qi "$huella_vieja" && echo "$linaje" | grep -qi "$huella_nueva" \
  || { echo "El APK no lleva la cadena de rotación de la clave antigua a la nueva."; echo "$linaje"; exit 1; }
echo "Cadena de rotación: clave antigua → clave nueva"
echo "Firmado con rotación: $salida"
