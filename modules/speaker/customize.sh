[ "$BOOTMODE" = true ] || abort "Magisk uygulamasından kur."
[ "$(getprop ro.product.device)" = haotian ] && [ "$(getprop ro.build.version.sdk)" = 36 ] && [ "$(getprop ro.build.version.incremental)" = OS3.0.308.0.WOBCNXM ] || abort "Bu test yalnızca incelenen 15 Pro sürümü içindir."
base=/data/adb/modules/ma131rx14
grep -qx 'version=1.6' "$base/module.prop" && [ ! -f "$base/disable" ] && [ ! -f "$base/remove" ] || abort "Önce etkin 131 BT Sink 1.6 gerekiyor."
. "$MODPATH/verify.sh"
if conflict;then abort "Önce eski HFP testlerinin anahtarlarını kapat.";fi
[ "$(digest "$cal")" = "$calhash" ] || abort "Mi ACDB sürümü farklı."
. "$MODPATH/assemble.sh" >"$MODPATH/test.acdb" || abort "Kopya oluşturulamadı"
[ "$(digest "$MODPATH/test.acdb")" = "$result" ] || abort "ACDB kopyası doğrulanamadı"
set_perm "$MODPATH/test.acdb" 0 0 0444
set_perm "$MODPATH/post-fs-data.sh" 0 0 0755
set_perm "$MODPATH/check.sh" 0 0 0755
ui_print "Tek açılış. Bluetooth ve taramayı kapatıp yeniden başlat."
ui_print "su -M -c 'sh /data/adb/modules/ma131split/check.sh'"
