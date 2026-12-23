[ "$BOOTMODE" = true ] || abort "Magisk uygulamasından kur."
. "$MODPATH/common.sh"
match_model || abort "Model veya HyperOS sürümü uyuşmuyor."
case "$(digest "$LIB")" in
 "$ORIG"|"$TEST") ;;
 *) abort "Bluetooth kütüphanesi uyuşmuyor.";;
esac
conflict && abort "Önce eski 131 Bluetooth modüllerini devre dışı bırak."
tool || abort "Sistemde gerekli nsenter aracı yok."
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
ui_print "Yeniden başlatmadan önce Bluetooth ve arka plan taramasını kapat."
ui_print "Açılıştan sonra check.sh sonucunda HAZIR yazana kadar açma."
ui_print "Kapatmak için modülü devre dışı bırakıp yeniden başlat."
