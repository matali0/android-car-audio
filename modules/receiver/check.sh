#!/system/bin/sh
cd "${0%/*}" || exit 1
. ./common.sh
if [ ! -s session ]; then echo "Başlatma bekleniyor"; exit 0; fi
if [ "$(cat session)" != "$(cat /proc/sys/kernel/random/boot_id)" ]; then echo "Bu açılışta modül henüz başlamadı"; exit 0; fi
cat status
if ! grep -q '^HAZIR' status; then
 [ ! -s errors ] || tail -3 errors
 exit 0
fi
for proc in $(pidof com.android.bluetooth); do
 val=$(digest "/proc/$proc/root$LIB" 2>/dev/null)
 case "$val" in
 "$TEST") echo "Bluetooth test kopyasını görüyor";;
 "$ORIG") echo "Bluetooth orijinal kütüphaneyi görüyor";;
 "") echo "Bluetooth dosyası okunamadı";;
 *) echo "Beklenmeyen Bluetooth kütüphanesi";;
 esac
 inode=$(stat -c %i receiver.so)
 if [ -n "$inode" ] && awk -v id="$inode" '$5==id && /receiver\.so|libbluetooth_jni\.so/{ok=1} END{exit !ok}' "/proc/$proc/maps" 2>/dev/null; then
  echo "Test kopyası süreç belleğinde görüldü"
 else
  echo "Test kopyasının yüklendiği doğrulanamadı"
 fi
done
for key in bluetooth.profile.hfp.hf.enabled bluetooth.profile.pbap.client.enabled; do
 echo "$key=$(getprop "$key")"
done
# Report profile names only. No numbers, device addresses or contacts.
dumpsys bluetooth_manager </dev/null 2>&1 | awk '
 /Failed transaction|Permission Denial/ {print "Servis listesi okunamadı"; failed=1}
 /^[[:space:]]*[Ss]tate: (ON|OFF)[[:space:]]*$/ && !power {power=$2; print "Bluetooth "power}
 /Profile: / {
  if ($2 ~ /^(A2dpSinkService|AvrcpControllerService|HeadsetClientService|HfpClientService|PbapClientService):?$/ && !seen[$2]++) print "Profile: "$2
  if ($2 ~ /^(HeadsetClientService|HfpClientService):?$/) hf=1
  if ($2 ~ /^PbapClientService:?$/) pb=1
 }
 END {
  if (!failed && power=="ON"){
   if (!hf) print "HFP Client servis listesinde görünmüyor"
   if (!pb) print "PBAP Client servis listesinde görünmüyor"
  }
 }'
