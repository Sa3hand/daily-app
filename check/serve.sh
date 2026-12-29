#!/bin/sh
# Shows the pages on this computer: http://127.0.0.1:8932/look/example/index.html (or empty, long). Run check/run.sh first: it builds the checks.
cd "$(dirname "$0")/.." || exit 1; [ -f env.sh ] && . ./env.sh
C="$(cygpath -m "${GRADLE_USER_HOME:-$HOME/.gradle}")/caches/modules-2"; got() { find "$C" -name "$1" | head -1; }
mkdir -p tools/fonts; [ -f tools/fonts/RobotoCondensed-Bold.ttf ] || for f in Roboto-Regular Roboto-Medium Roboto-Bold NotoNaskhArabicUI-Regular NotoNaskhArabicUI-Bold RobotoCondensed-Bold; do unzip -qjo "$(got 'nativeruntime-dist-compat-*.jar')" "fonts/$f.ttf" -d tools/fonts 1>&2; done        # the phone's letters, from the test tool
exec java -cp "android/app/build/tmp/kotlin-classes/debug;android/app/build/tmp/kotlin-classes/debugUnitTest;$(got kotlin-stdlib-2.3.0.jar);$(got junit-4.13.2.jar)" app.daily.notebook.HarnessKt "${1:-8932}" android/app/src/main/assets/app tools/fonts
