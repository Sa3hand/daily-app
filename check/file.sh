#!/bin/sh
# Is the app file right? sh check/file.sh FILE.apk "1 0.1"  (the number and the name of the version)
E="$(dirname "$0")/../env.sh"; [ -f "$E" ] && . "$E"; A="$1"; bad=0; is() { if [ "$2" = "$3" ]; then echo "ok   $1: $2"; else echo "BAD  $1: $2 (should be $3)"; bad=1; fi; }
B=$(aapt2 dump badging "$A" | tr -d '\r'); has() { echo "$B" | sed -n "$1" | head -1; }
is "app ID" "$(has "s/^package: name='\([^']*\)'.*/\1/p")" app.daily.notebook
is "version" "$(has "s/.*versionCode='\([0-9]*\)' versionName='\([^']*\)'.*/\1 \2/p")" "$2"
is "from Android 12" "$(has "s/^minSdkVersion:'\(.*\)'/\1/p")" 31
is "made for Android 16" "$(has "s/^targetSdkVersion:'\(.*\)'/\1/p")" 36
is "allowed to" "$(echo "$B" | sed -n "s/^uses-permission: name='android.permission.\([^']*\)'.*/\1/p" | sort | tr '\n' ' ')" "POST_NOTIFICATIONS RECEIVE_BOOT_COMPLETED VIBRATE "
is "for testing only" "$(echo "$B" | grep -c application-debuggable)" 0
[ -z "$OWN_KEY" ] || is "signed with the own key" "$(apksigner.bat verify --print-certs "$A" 2>/dev/null | tr -d '\r' | sed -n 's/.*SHA-256 digest: //p' | head -1)" "$OWN_KEY"        # the SHA-256 of your certificate
is "kept when deleted" "$(aapt2 dump xmltree --file AndroidManifest.xml "$A" | tr -d '\r' | sed -n 's/.*hasFragileUserData[^=]*=\([a-z]*\).*/\1/p')" true
is "personal words inside" "$(unzip -p "$A" | tr -d '\0' | grep -aicF -e "$USERNAME" -e 'gmail' -e 'C:\Users' -e 'C:/Users')" 0
exit $bad
