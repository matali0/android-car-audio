#!/system/bin/sh
cd "${0%/*}" || exit 1
umask 077
[ ! -e disable ] && [ ! -e remove ] || exit 0
boot=$(cat /proc/sys/kernel/random/boot_id)
[ -n "$boot" ] || exit 1
[ "$(cat session 2>/dev/null)" != "$boot" ] || exit 0
. ./common.sh
echo "$boot" >session || exit 1
echo "Sistem açılıyor. Biraz bekle." >status
stop_test(){ echo "DURDU - $*" >status; exit 1; }
n=0
while [ "$(getprop sys.boot_completed)" != 1 ]; do
 [ "$n" -lt 160 ] || stop_test "Açılış zaman aşımı"
 n=$((n+1))
 sleep 1
done
conflict && stop_test "Eski test modülü açık"
verify_device || stop_test "Sürüm veya sistem dosyası farklı"
tool || stop_test "nsenter yok"
n=0
while :; do
 pid=$(/system/bin/pidof zygote64 2>/dev/null)
 case "$pid" in ""|*[!0-9]*) ;; *) break;; esac
 [ "$n" -lt 29 ] || stop_test "Android 64 bit başlatıcısı 30 denemede doğrulanamadı"
 sleep 1
 n=$((n+1))
done
nsid=$(readlink "/proc/$pid/ns/mnt") || stop_test "Android dosya görünümü okunamadı"
same_view(){ [ -n "$nsid" ] && [ "$(readlink "/proc/$pid/ns/mnt")" = "$nsid" ]; }
# Only run bundled file utilities with the Android mount view. No process injection.
view(){
 same_view || return 1
 if [ "$NS" = magisk ]; then
  "$BB" nsenter -t "$pid" -m -- "$BB" "$@"
 else
  /system/bin/nsenter -t "$pid" -m -- "$BB" "$@"
 fi
}
sum_view(){
 value=$(view sha256sum "$LIB" 2>>errors) || return 1
 echo "${value%% *}"
}
n=0
until why=$(bt_idle); do
 echo "Bekleniyor - $why" >status
 [ "$n" -lt 45 ] || stop_test "$why"
 sleep 2
 n=$((n+1))
done
: > errors
echo "Android Bluetooth kütüphanesi kontrol ediliyor" >status
v=$(sum_view) || stop_test "Android dosya görünümünde okuma başarısız"
[ "$v" = "$ORIG" ] || stop_test "Android farklı bir Bluetooth sürümü kullanıyor"
COPY="$PWD/receiver.so"
rm -f "$COPY" || stop_test "Önceki açılışın kopyası kaldırılamadı"
cp "$LIB" "$COPY" || stop_test "Dosya kopyalanamadı"
dd if=test.bin of="$COPY" bs=1 seek=6069104 conv=notrunc 2>/dev/null || stop_test "Kopya yazılamadı"
[ "$(digest "$COPY")" = "$TEST" ] || stop_test "Kopya doğrulanamadı"
ctx=$(/system/bin/ls -Zd "$LIB" | awk '{print $1}')
case "$ctx" in u:object_r:*:s0) ;; *) stop_test "Dosya etiketi okunamadı";; esac
chmod 0444 "$COPY" && /system/bin/chcon "$ctx" "$COPY" || stop_test "Dosya izinleri"
[ ! -e remove ] || stop_test "Kaldırma bekliyor"
why=$(bt_idle) || stop_test "$why"
view mount -o bind "$COPY" "$LIB" 2>>errors || stop_test "Geçici bağlantı kurulamadı"
rollback(){
 view umount "$LIB" 2>>errors || echo "Geçici bağlantı kaldırılamadı" >>errors
 stop_test "$1 - yeniden başlat"
}
v=$(sum_view) || rollback "Geçici dosya okunamadı"
[ "$v" = "$TEST" ] || rollback "Android geçici kopyayı görmüyor"
same_view || rollback "Android yeniden başladı"
why=$(bt_idle) || rollback "$why"
for setting in bluetooth.profile.a2dp.sink.enabled=true bluetooth.profile.avrcp.controller.enabled=true bluetooth.a2dp.src_sink_coexist.enabled=false bluetooth.profile.a2dp.source.enabled=false bluetooth.profile.avrcp.target.enabled=false; do
 key=${setting%=*}
 val=${setting#*=}
 resetprop -n "$key" "$val" && [ "$(getprop "$key")" = "$val" ] || rollback "$key ayarı doğrulanamadı"
done
# Keep the known-good music setup even when a voice or contacts property is unavailable.
warn=""
for key in bluetooth.profile.hfp.hf.enabled bluetooth.profile.pbap.client.enabled; do
 if ! resetprop -n "$key" true || [ "$(getprop "$key")" != true ]; then
  warn="$warn $key"
 fi
done
echo "HAZIR - Bluetooth açılabilir" >status
if [ -n "$warn" ]; then echo "Uygulanamayan ayar$warn" >>status; fi
