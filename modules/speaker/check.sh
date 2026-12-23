#!/system/bin/sh
cd "${0%/*}" || exit 1
. ./verify.sh || exit 1
stop(){ echo "DURDU - $1"; exit 1; }
boot=$(cat /proc/sys/kernel/random/boot_id)
[ -n "$boot" ] && [ "$(cat session 2>/dev/null)" = "$boot" ] || stop "Bu açılışta etkin test yok."
grep -qx OK status || { cat status; exit 1; }
found=0
for m in $(grep -l 'libhfp_pal.so' /proc/[0-9]*/maps 2>/dev/null); do
 found=1
 inode=$(stat -c %i test.acdb)
 [ -n "$inode" ] && awk -v i="$inode" '$5==i && /[.]acdb/ {ok=1} END{exit !ok}' "$m" || stop "Ses servisi test kopyasını belleğe yüklememiş. Arama yapma."
 [ "$(digest "${m%/maps}/root$cal")" = "$result" ] || stop "ACDB kopyası görünmüyor. Yeniden başlat."
 [ "$(digest "${m%/maps}/root$src")" = "$stock" ] || stop "Eski XML hâlâ etkin. Yeniden başlat."
done
[ "$found" = 1 ] || stop "Ses servisi bulunamadı."
base=/data/adb/modules/ma131rx14
n=0
while ! grep -q '^HAZIR' "$base/status" || [ "$(getprop bluetooth.profile.hfp.hf.enabled)" != true ] || [ "$(getprop bluetooth.profile.a2dp.sink.enabled)" != true ] || ! cmp -s "$base/session" session;do
 n=$((n+1)); [ "$n" -le 60 ] || stop "1.6 hazır değil. Bluetooth açma."
 sleep 1
done
exec /system/bin/sh "$PWD/record.sh"
