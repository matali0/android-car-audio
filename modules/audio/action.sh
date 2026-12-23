#!/system/bin/sh
cd "${0%/*}" || exit 1
if [ -f speaker ];then
 rm -f speaker || exit 1
 echo "Sonraki açılışta deneysel ahize ve hoparlör."
else
 touch speaker || exit 1
 echo "Sonraki açılışta 2.2 hoparlör profili."
fi
echo "Bluetooth ve taramayı kapatıp yeniden başlat."
