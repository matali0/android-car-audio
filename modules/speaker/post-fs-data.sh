#!/system/bin/sh
cd "${0%/*}" || exit 1
umask 077
: >disable || exit 1
cat /proc/sys/kernel/random/boot_id >session || exit 1
exec 2>errors
. ./verify.sh || exit 1
mounted=
stop(){
 for path in $mounted; do umount "$path" || echo "Yeniden başlatma gerekiyor" >&2; done
 echo "DURDU - $1. Yeniden başlat." >status
 exit 1
}
echo "Hazırlanıyor" >status
base=/data/adb/modules/ma131rx14
[ ! -e "$base/disable" ] && [ ! -e "$base/remove" ] && grep -qx 'version=1.6' "$base/module.prop" || stop "1.6 devre dışı"
if conflict;then stop "Eski test etkin";fi
[ "$(digest "$src")" = "$stock" ] && [ "$(digest "$cal")" = "$calhash" ] && [ "$(digest test.acdb)" = "$result" ] || stop "Önceki değişiklik veya farklı dosya"
ctx=$(/system/bin/ls -Zd "$cal" | awk '{print $1}')
case "$ctx" in u:object_r:*:s0) ;; *) stop "Etiket okunamadı";; esac
/system/bin/chcon "$ctx" test.acdb || stop "Etiket uygulanamadı"
cat /proc/uptime >mount-start
mount -o bind "$PWD/test.acdb" "$cal" || stop "Kopya bağlanamadı"
mounted=$cal
[ "$(digest "$cal")" = "$result" ] || stop "Kopya görünmüyor"
cat /proc/uptime >mount-end
echo OK >status
