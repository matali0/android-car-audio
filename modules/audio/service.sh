#!/system/bin/sh
cd "${0%/*}" || exit 1
cmp -s session /proc/sys/kernel/random/boot_id || exit 1
grep -qx OK status || exit 1
n=0
while [ "$(getprop sys.boot_completed)" != 1 ];do
 sleep 4
 n=$((n+1)); [ "$n" -lt 120 ] || exit 1
done
p=$(pidof audioserver)
sleep 12
[ -n "$p" ] && [ "$(pidof audioserver)" = "$p" ] && grep -l libhfp_pal.so /proc/[0-9]*/maps >/dev/null 2>&1 && rm -f pending
