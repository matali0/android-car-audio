#!/system/bin/sh
cd "${0%/*}" || exit 1
. ./verify.sh || exit 1
stop(){ echo "DURDU - $1"; exit 1; }
boot=$(cat /proc/sys/kernel/random/boot_id)
[ -n "$boot" ] && [ "$(cat session 2>/dev/null)" = "$boot" ] || stop "Bu açılışta etkin test yok."
grep -qx OK status || { cat status; exit 1; }
case "$(cat active)" in
 ear) expect=$earhash; xml=$xmlhash; rmexp=$rmhash;label="Ahize ve hoparlör";;
 speaker) expect=$result;xml=$stock;rmexp=$rmstock;label="2.2 hoparlör";;
 *) stop "Profil saptanamadı";;
esac
base=/data/adb/modules/ma131rx14
n=0
while ! grep -q '^HAZIR' "$base/status" || [ "$(getprop bluetooth.profile.hfp.hf.enabled)" != true ] || [ "$(getprop bluetooth.profile.a2dp.sink.enabled)" != true ] || ! cmp -s "$base/session" session;do
 n=$((n+1)); [ "$n" -le 60 ] || stop "1.6 hazır değil."
 sleep 1
done
found=0
for m in $(grep -l 'libhfp_pal.so' /proc/[0-9]*/maps 2>/dev/null); do
 p=${m%/maps}
 [ "$(digest "$p/root$cal")" = "$expect" ] && [ "$(digest "$p/root$src")" = "$xml" ] && [ "$(digest "$p/root$rmfile")" = "$rmexp" ] || stop "Ses servisinde profil farklı"
 inode=$(stat -c %i "$cal")
 if [ -n "$inode" ] && awk -v i="$inode" '$5==i && /[.]acdb/ {ok=1} END{exit !ok}' "$m";then found=1;fi
 for fd in "$p"/fd/*;do [ "$fd" -ef "$cal" ] && found=1;done
done
[ "$found" = 1 ] || stop "Ses servisinde açık ACDB doğrulanamadı"
echo "Profil doğrulandı • $label"
if [ "$1" = izle ];then exec /system/bin/sh "$PWD/record.sh";fi
echo "HAZIR • Bluetooth açılabilir. Otomatik aktarım ayrıca Vector kapsamına bağlı."
