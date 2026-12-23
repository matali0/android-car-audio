#!/usr/bin/env bash
# Offline only. Never mount or execute Android startup scripts on the host.
set -eu
cd "$(dirname "$0")/.."
for f in modules/*/*.sh; do sh -n "$f"; done
bash -n tools/build.sh
base=$(realpath "${1:?Supply a local directory containing the original odm and apex subtrees}")
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
check(){
 [ "$(digest "$1")" = "$2" ] || { echo "Uyuşmadı $1" >&2; exit 1; }
 echo "OK ${1##*/}"
}
. modules/receiver/common.sh
check "$base$LIB" "$ORIG"
cp "$base$LIB" "$tmp/bt"
chmod u+w "$tmp/bt"
dd if=modules/receiver/test.bin of="$tmp/bt" bs=1 seek=6069104 conv=notrunc status=none
check "$tmp/bt" "$TEST"
cp -r modules/audio "$tmp/audio"
MODPATH=$tmp/audio
. "$MODPATH/verify.sh"
cal=$base$cal
src=$base$src
rmfile=$base$rmfile
check "$cal" "$calhash"
check "$src" "$stock"
check "$rmfile" "$rmstock"
diff -r modules/audio/data modules/speaker/data
cmp modules/audio/assemble.sh modules/speaker/assemble.sh
. "$MODPATH/assemble.sh" >"$MODPATH/test.acdb"
check "$MODPATH/test.acdb" "$result"
. "$MODPATH/receiver.sh" >"$MODPATH/ear.acdb"
check "$MODPATH/ear.acdb" "$earhash"
sed "1319r $MODPATH/mic.xml" "$src" >"$tmp/kv.xml"
sed "136r $MODPATH/route.xml" "$rmfile" >"$tmp/res.xml"
check "$tmp/kv.xml" "$xmlhash"
check "$tmp/res.xml" "$rmhash"
