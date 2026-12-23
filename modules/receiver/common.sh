LIB=/apex/com.android.bt/lib64/libbluetooth_jni.so
ORIG=ebc1975ae8cb6dba02c482ec62b8601cb5cd2ca0bf55a67dc86659d770e5d033
TEST=b5c55b9825f6b5700580e05b43b5ffca353aa6046dfcc73369d7dd8cd21fe433
digest() { sha256sum "$1" | cut -d ' ' -f1; }
match_model(){
 [ "$(getprop ro.product.device)" = haotian ] &&
 [ "$(getprop ro.build.version.sdk)" = 36 ] &&
 [ "$(getprop ro.build.version.incremental)" = OS3.0.308.0.WOBCNXM ]
}
verify_device(){
 match_model &&
 [ "$(digest "$LIB")" = "$ORIG" ]
}
conflict(){
 for m in ma131bttest ma131sink ma131rx12 ma131rx13; do
  d=/data/adb/modules/$m
  if [ -d "$d" ] && [ ! -f "$d/disable" ] && [ ! -f "$d/remove" ]; then return 0; fi
 done
 return 1
}
BB=/data/adb/magisk/busybox
tool(){
 if [ -x "$BB" ] && "$BB" --list | grep -qx nsenter; then
  NS=magisk
 elif [ -x /system/bin/nsenter ]; then
  NS=android
 else return 1
 fi
}
bt_idle(){
 V=$(settings get global bluetooth_on </dev/null 2>/dev/null | tr -d '\r')
 [ "$V" = 0 ] || { echo "Bluetooth kapalı olmalı (durum ${V:-okunamadı})"; return 1; }
 if pidof com.android.bluetooth >/dev/null 2>&1; then
  V=$(settings get global ble_scan_always_enabled </dev/null 2>/dev/null | tr -d '\r')
  echo "Bluetooth süreci çalışıyor. Arka plan taraması ${V:-bilinmiyor}"
  return 1
 fi
}
