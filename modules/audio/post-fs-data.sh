#!/system/bin/sh
cd "${0%/*}" || exit 1
umask 077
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
[ "$(getprop ro.product.device)" = haotian ] && [ "$(getprop ro.build.version.incremental)" = OS3.0.308.0.WOBCNXM ] || stop "ROM değişti"
[ "$(digest "$src")" = "$stock" ] && [ "$(digest "$cal")" = "$calhash" ] && [ "$(digest "$rmfile")" = "$rmstock" ] || stop "Sistem dosyaları farklı"
if [ -f pending ];then
 if grep -qx ear pending;then touch speaker || exit 1
 else touch disable;stop "Önceki açılış tamamlanamadı";fi
fi
mode=ear
[ ! -f speaker ] || mode=speaker
echo "$mode" >pending || exit 1
echo "$mode" >active || exit 1
bindcopy(){
 [ "$(digest "$1")" = "$3" ] || stop "Kopya bozuk"
 ctx=$(/system/bin/ls -Zd "$2" | awk '{print $1}')
 case "$ctx" in u:object_r:*:s0) ;; *) stop "Etiket okunamadı";; esac
 /system/bin/chcon "$ctx" "$1" || stop "Etiket uygulanamadı"
 mount -o bind "$PWD/$1" "$2" || stop "Bağlanamadı"
 mounted="$2 $mounted"
 [ "$(digest "$2")" = "$3" ] || stop "Doğrulama başarısız"
}
cat /proc/uptime >mount-start
if [ "$mode" = ear ];then
 bindcopy kv.xml "$src" "$xmlhash"
 bindcopy res.xml "$rmfile" "$rmhash"
 bindcopy ear.acdb "$cal" "$earhash"
else
 bindcopy test.acdb "$cal" "$result"
fi
cat /proc/uptime >mount-end
echo OK >status
