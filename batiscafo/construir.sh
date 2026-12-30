#!/bin/bash
# Compila, firma y publica el APK en publicado/. Uso:
#   ANDROID_SDK=<sdk> FIRMA=<almacén .p12> FIRMA_CLAVE=<archivo con la clave> ./construir.sh <código> <nombre> "<notas>"
# Requiere build-tools 36.0.0, plataforma android-36 y Java 17+. Sin dependencias externas.
set -euo pipefail
cd "$(dirname "$0")"; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS
COD=$1; NOM=$2; NOTAS=$3; BT="$ANDROID_SDK/build-tools/36.0.0"; AJ="$ANDROID_SDK/platforms/android-36/android.jar"; T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
SAL=${SALIDA:-publicado}; mkdir -p "$SAL" "$T/cls" "$T/pru"
# 1) pruebas: si fallan no hay APK
javac -d "$T/pru" -encoding UTF-8 src/co/batiscafo/pinball/{Mesa,Fisica,Reglas}.java pruebas/PruebaJuego.java
java -cp "$T/pru" PruebaJuego assets/mesa.txt 30 | tail -1
# 2) código y recursos
javac -Xlint:-options -nowarn -source 8 -target 8 -bootclasspath "$AJ:$BT/core-lambda-stubs.jar" -d "$T/cls" -encoding UTF-8 src/co/batiscafo/pinball/*.java
[ -f "$T/cls/co/batiscafo/pinball/Principal.class" ] || { echo 'ERROR: el código no compiló'; exit 1; }
"$BT/d8" --release --min-api 24 --lib "$AJ" --output "$T" $(find "$T/cls" -name '*.class')
"$BT/aapt2" compile --dir res -o "$T/res.zip"
"$BT/aapt2" link -o "$T/a.apk" -I "$AJ" --manifest AndroidManifest.xml --min-sdk-version 24 --target-sdk-version 36 --version-code "$COD" --version-name "$NOM" -A assets -0 ogg -0 webp -0 png "$T/res.zip"
(cd "$T" && zip -qj a.apk classes.dex)
"$BT/zipalign" -f 4 "$T/a.apk" "$T/b.apk"
APK="Pinball-$NOM.apk"
"$BT/apksigner" sign --ks "$FIRMA" --ks-type PKCS12 --ks-pass "file:$FIRMA_CLAVE" --min-sdk-version 24 --out "$SAL/$APK" "$T/b.apk"
rm -f "$SAL/$APK.idsig"; "$BT/apksigner" verify --min-sdk-version 24 "$SAL/$APK"
# 3) version.json que lee el actualizador
python3 - "$SAL" "$APK" "$COD" "$NOM" "$NOTAS" <<'P'
import sys, json, hashlib, os
s, a, c, n, t = sys.argv[1:]; b = open(os.path.join(s, a), 'rb').read()
json.dump(dict(codigo=int(c), nombre=n, apk=a, bytes=len(b), sha256=hashlib.sha256(b).hexdigest(), notas=t), open(os.path.join(s, 'version.json'), 'w'), ensure_ascii=False, indent=1)
print(a, round(len(b) / 1e6, 2), 'MB')
P
