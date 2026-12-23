[ "$BOOTMODE" = true ] || abort "Magisk uygulamasından kur."
[ "$(getprop ro.product.device)" = haotian ] && [ "$(getprop ro.build.version.sdk)" = 36 ] && [ "$(getprop ro.build.version.incremental)" = OS3.0.308.0.WOBCNXM ] || abort "Bu test yalnızca incelenen 15 Pro sürümü içindir."
base=/data/adb/modules/ma131rx14
grep -qx 'version=1.6' "$base/module.prop" && [ ! -f "$base/disable" ] && [ ! -f "$base/remove" ] || abort "Önce etkin 131 BT Sink 1.6 gerekiyor."
. "$MODPATH/verify.sh"
if conflict;then abort "Önce eski HFP testlerinin anahtarlarını kapat.";fi
[ "$(digest "$src")" = "$stock" ] && [ "$(digest "$rmfile")" = "$rmstock" ] || abort "Orijinal XML gerekli. Eski testleri kapatıp yeniden başlat."
case "$(digest "$cal")" in
 "$calhash") . "$MODPATH/assemble.sh" >"$MODPATH/test.acdb" || abort "Kopya oluşturulamadı";;
 "$result") cp "$cal" "$MODPATH/test.acdb" || abort "2.2 aktarılamadı";;
 *) abort "Tanımsız ses profili. Önce eski modülü kapatıp yeniden başlat.";;
esac
[ "$(digest "$MODPATH/test.acdb")" = "$result" ] || abort "2.2 doğrulanamadı"
. "$MODPATH/receiver.sh" >"$MODPATH/ear.acdb" || abort "Ahize kopyası oluşturulamadı"
sed "1319r $MODPATH/mic.xml" "$src" >"$MODPATH/kv.xml"
sed "136r $MODPATH/route.xml" "$rmfile" >"$MODPATH/res.xml"
[ "$(digest "$MODPATH/ear.acdb")" = "$earhash" ] && [ "$(digest "$MODPATH/kv.xml")" = "$xmlhash" ] && [ "$(digest "$MODPATH/res.xml")" = "$rmhash" ] || abort "Ahize dosyası doğrulanamadı"
for f in test.acdb ear.acdb kv.xml res.xml;do set_perm "$MODPATH/$f" 0 0 0444;done
for f in post-fs-data.sh action.sh check.sh service.sh;do set_perm "$MODPATH/$f" 0 0 0755;done
ui_print "1.6 açık kalsın. Bluetooth ve arka plan taraması kapalıyken yeniden başlat."
ui_print "Ahize deneysel. Sesi önce düşük tut, telefonu kulağından uzakta dene."
