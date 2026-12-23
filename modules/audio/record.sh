#!/system/bin/sh
# POCO HFP 3.0 | salt okunur inceleme. Root yalnızca sistem tanılama erişimi için.
BB=/data/adb/magisk/busybox
[ -x "$BB" ] || { echo "Magisk BusyBox bulunamadı";exit 1; }
if [ "$1" != --ash131 ];then export ASH_STANDALONE=1; exec "$BB" ash "$0" --ash131;fi
[ "$(id -u)" = 0 ] || { echo "su -M gerekli";exit 1; }
umask 077
export PATH=/system/bin:/system/xbin:/vendor/bin
D=$(mktemp -d /data/local/tmp/pocohfp.XXXXXXXX) || exit 1
cd "$D" || exit 1
mkdir report report/files
out=/sdcard/Download
name=HFP-Ses-$(date +%Y%m%d-%H%M%S)-$$.tar.gz
cleanup(){
 for pid in $halread $halparse $collector $lp $snap $hist $parser;do kill "$pid" 2>/dev/null;done
 cd /;case "$D" in /data/local/tmp/pocohfp.????????) rm -rf "$D";; esac
}
trap cleanup EXIT
trap 'exit 1' HUP TERM
exec 2>diagnostic-errors
[ -d "$out" ] && [ -w "$out" ] || { echo "Download klasörüne erişilemedi";exit 1; }
: >report/live.events
: >report/history.events
: >signal
: >report/stages
cat >log.awk <<'END131'
# Only recognized session markers, audio subsystem rows and audio route tokens.
function row(s, t) {
 if (length(s)==0) return
 gsub(/([0-9a-fA-FxX][0-9a-fA-FxX]:){5}[0-9a-fA-FxX][0-9a-fA-FxX]/,"[peer]",s)
 gsub(/[0-9a-fA-FxX][0-9a-fA-FxX]:[0-9a-fA-FxX][0-9a-fA-FxX]:[0-9a-fA-FxX][0-9a-fA-FxX]:[0-9a-fA-FxX][0-9a-fA-FxX]:[0-9a-fA-FxX][0-9a-fA-FxX]:[0-9a-fA-FxX][0-9a-fA-FxX]/,"[peer]",s)
 t=$1" "$2" "$3" "$4" "$5" "substr(s,1,500)
 if(t==last)return
 last=t
 if(bytes < cap){print t; bytes+=length(t)+1}
 else if(!overflow++){print "DETAIL_LIMIT";fflush()}
}
function event(s) {
 if(s==""||prev==$2 s)return
 prev=$2 s
 print $1,$2,$3,$4,s >> events
 close(events)
 if(live && (s=="START"||s=="SCO_ON"||s=="SCO_OFF"||s=="REJECT"||s=="ACCEPT"||s=="ENDCALL"||s=="HELD"||s~/^FAIL_/)){
   print s >> "signal";close("signal")
 }
}
function pick(re){if(match($0,re))return substr($0,RSTART,RLENGTH);return ""}
BEGIN{cap=live?12582912:4194304}
NF<6 || $2 !~ /^[0-9][0-9]:/ {next}
{
 tag=$6;sub(/:$/,"",tag); msg=$0; sub(/^[^ ]+[ ]+[^ ]+[ ]+[^ ]+[ ]+[^ ]+[ ]+[^ ]+[ ]+/,"",msg)
 if(tag=="PocoHfp" && $NF~/^(LOCAL_DIAL|LOCAL_AUDIO|READY)$/){event($NF);next}
 low=tolower(msg)
 if(tag=="HeadsetClientStateMachine"||tag=="HfpClientConnection"||tag=="HfpClientDeviceBlock"||tag=="HfpClientConnectionService"||tag=="Telecom"){
   if(tag=="Telecom" && /updateCallAudioState/){r=pick("route: [A-Z_]+");if(r!="" && r!=route){event(r);route=r};next}
   if(tag=="Telecom" && !/HfpClientConnectionService/)next
   if(/Disconnect SCO/)event("REJECT")
   if(/mAcceptCall=true/)event("ACCEPT")
   if(/mAcceptCall=false/)event("ACCEPT_FALSE")
   if(/Audio state .*->2[[:space:]]*$/)event("SCO_ON")
   if(/Audio state .*->0[[:space:]]*$/)event("SCO_OFF")
   if(/mState: HELD|-> ON_HOLD|onHold /)event("HELD")
   if(/mState: TERMINATED|-> DISCONNECTED|onDisconnect /)event("ENDCALL")
   s=pick("mState: [A-Z_]+|Setting sampling rate as [0-9]+|acceptCall: [(][0-9]+[)]|mAudioRouteAllowed=[a-z]+|hfp_enable=[a-z]+|hf_volume [0-9]+|Audio state changed: [^ ]+ [0-9]+|onUnhold|onHold|mAudioWbs is [a-z]+|mAudioSWB is [a-z]+")
   if(s!="")event(s)
   next
 }
 if(tag=="bluetooth-a2dp"){s=pick("BTA_SYS_SCO_(OPEN|CLOSE)");if(s!="")event(s);next}
 if(tag=="AHAL_HFP_QTI"){
   if(/start_hfp HFP start enter/){event("START");tid=$4}
   if(/rx stream.*fail/)event("FAIL_RX " $NF)
   if(/tx stream.*fail/)event("FAIL_TX " $NF)
   if(/stop_hfp/)event("STOP_HFP")
   if(!/parameters (enter|Exit)/)row(msg)
   next
 }
 if(tag=="kv_xml_parser" && /key\[/) {
   s=pick("key\\[[A-Za-z0-9_]+\\] value\\[[A-Za-z0-9_ -]+\\]")
   if(s!=""){row(s);if(s~/HFP_|Speaker_Mic|BT_Rx|BT_Tx|Handset|Speaker|SCO/)event(s)}
   next
 }
 if(tag=="AHAL_Bluetooth_QTI" && /setHfpConfig|setScoConfig/){row(msg);next}
 if(tag=="DeviceHalAidl" || tag=="AudioFlingerImpl"){s=pick("hfp_(enable|volume|set_sampling_rate)=[0-9.a-z]+");if(s!="")row(s);next}
 if(tag ~ /^(PAL|AGM|ACDB|GSL|gsl|acdb|AudioReach|AHAL_[A-Za-z_]+|audio_hw_primary|tinyalsa|alsa|bt_stack|bt_btif|bt_btm|btif_hf_client)$/){
   if(low~/tel:|sip:|phone.?number|subscriber|address=|device.name|call.?list|contact|caller|uuid|package.name|at[+]clc|device_address|url=|token=/)next
   if(tag~/^bt/ && low!~/sco|esco|btm_sco/)next
   if(low~/rwacdbtunnel|rw_acdb_param|params_to_acdb_tunnel|rw_acdb_tunnel|gef_rw_param|mismatching streamtype|screen_state|is.a2hallowed/)next
   if(/Unable to find the graph key vector/)event("ACDB_MISS")
   if(/Graph start failed/)event("DSP_FAIL")
   if(/graph open failed/)event("GRAPH_FAIL")
   if(low~/hfp|sco|btfm|graph|gkv|metadata_print: (81|84|92):|pcm|loopback|usecasekv|resourcemanager.*xml|acdb.*[.]|[.]acdb|[.]xml|devicepp|routing|stream_start|session_connect|backend|speaker|handset|tag: 0x|ecns|nrec|[[:space:]]-19/ || ($4==tid && tid!="") || $5~/^[EW]$/)row(msg)
 }
}
END131
cat >summary.awk <<'END131'
/ START$/ {start++; tx=0; rx=0;active=1}
/ REJECT$/ {reject++}
/ SCO_ON$/ {sco++}
/ FAIL_RX /{rx++;rf++}
/ FAIL_TX /{tx++;tf++;code=$NF}
/ DSP_FAIL$/{dsp++}
/ ACDB_MISS$/ {ac++}
/ GRAPH_FAIL$/ {gf++}
/value\[HFP_Tx_Playback\]/ {play++}
/value\[HFP_Tx_Capture\]/ {cap++}
/value\[HFP_Rx_Playback\]/ {rp++}
/value\[HFP_Rx_Capture\]/ {rc++}
/key\[DeviceRX\] value\[Speaker\]/ {sp++}
/key\[DeviceRX\] value\[Handset\]/ {hs++}
END{
 print "HFP başlatma",start+0,"| SCO ret",reject+0,"| SCO bağlı",sco+0
 print "RX hata",rf+0,"| TX hata",tf+0,"| ACDB eşleşme hatası",ac+0
 print "Görülen anahtarlar (satır sayısı)"
 print "RX playback/capture",rp+0,rc+0
 print "Hoparlör",sp+0,"| Ahize",hs+0
 if(!start)print "Canlı başlatma görülmedi. Geçmiş ve yapılandırma ayrıca incelenmeli."
 if(tf)print "TX son hata",code
 if(dsp)print "DSP başlatma hatası görüldü."
 
 if(rf)print "RX başlatma hatası görüldü."
 if(sco && !tf && !rf)print "SCO bağlantısı görüldü. Duyulur ses ayrıca doğrulanmalı."
}
END131
now(){ cut -d. -f1 /proc/uptime; }
stamp(){ date '+%m-%d %H:%M:%S'; }
stage(){ echo "$(stamp) uptime=$(now) $*" >>report/stages; }
# No calls, no microphone capture, no system changes.
bt(){
 timeout 5 /system/bin/dumpsys bluetooth_manager </dev/null | awk '
 /Profile: /{h=($2=="HeadsetClientService");if(h||$2~/^A2dpSinkService|AvrcpControllerService/)print $1,$2}
 h && /mCurrentDevice:/{print "peer=redacted"}
 h && $1~/^(mAudioState:|mAudioWbs:|mAudioSWB:|mAudioRouteAllowed:|mInBandRing:|mCallActive:)$/ && $2~/^(true|false|[0-9]+)$/{print $1,$2}
 h && /curState=/{if(match($0,/curState=[A-Za-z]+/))print substr($0,RSTART,RLENGTH)}
 h && /mState: / && !/rec\[/{if(match($0,/mState: [A-Z_]+/)) print substr($0,RSTART,RLENGTH)}'
}
snapshots(){
 label=$1
 {
 stamp
 bt
 timeout 4 /system/bin/dumpsys audio </dev/null | grep -iE 'mScoAudioState|mBluetoothScoOn|mBluetoothScoOnApplied|mScoConnectionState|mScoAudioMode|mMode=|mAudioMode=|mModeOwner|mCommunicationRouteClients|mBluetoothA2dpSuspended|mBluetoothScoSuspended' | sed -nE 's/^[[:space:]]*([A-Za-z]+)[ =:]+([a-zA-Z_0-9-]+).*/\1=\2/p' | head -40
 timeout 5 /system/bin/dumpsys media.audio_policy </dev/null | grep -Eo 'AUDIO_(DEVICE_(IN|OUT)_[A-Z0-9_]+|MODE_[A-Z_]+|STREAM_[A-Z_]+)' | sort | uniq -c
 timeout 5 /system/bin/dumpsys media.audio_flinger </dev/null | grep -iE '^[[:space:]]*(sample rate|HAL format|standby:|output device|input device|channel mask|HAL frame count|mode:|HAL sample rate|frame size|AudioStreamOut|AudioStreamIn)' | grep -viE 'address|name|tel:|[[:xdigit:]]{2}:[[:xdigit:]]{2}:' | cut -c1-145 |head -120
 for pid in $(cat hal);do ls -l /proc/$pid/fd/ | grep -oE '/dev/(snd/|msm_|audio)[a-zA-Z_0-9.-]+' | sort | uniq -c;done
 for f in /proc/asound/card*/pcm*/sub*/status;do [ -f "$f" ] && { echo "$f";head -4 "$f"; };done
 if command -v tinymix >/dev/null;then timeout 4 tinymix | grep -iE 'BTFM|SCO|HFP|BT_AUDIO' |cut -c1-190|head -80;fi
 stamp
 } >report/"$label".state
}
identify(){
 : >hal
 for m in $(grep -l 'libhfp_pal.so' /proc/[0-9]*/maps 2>/dev/null);do
 pid=${m#/proc/};pid=${pid%/maps}
 echo "$pid" >>hal
 done
 if [ ! -s hal ];then grep -l 'libaudiocorehal.qti.so' /proc/[0-9]*/maps 2>/dev/null | cut -d/ -f3 >hal;fi
}
collect(){
 {
 stamp;cat /proc/uptime
 cat /data/adb/modules/pocohfp/mount-start /data/adb/modules/pocohfp/mount-end
 /system/bin/getconf CLK_TCK
 for pid in $(cat hal);do
  echo "hal=$pid";awk '{print "start_ticks=" $22}' /proc/$pid/stat
  sha256sum /proc/$pid/root/odm/etc/usecaseKvManager.xml /proc/$pid/root/odm/etc/acdbdata/Mi/Mi_acdb_cal.acdb
 done
 } >report/platform
}
echo "POCO HFP 3.0 • kayıt hazırlanıyor. Görüşme sesi kaydedilmez."
stage beginning
identify
# Preserve the relevant events still in the buffers, then keep a live stream.
logs='PocoHfp:I HeadsetClientStateMachine:V HfpClientDeviceBlock:V HfpClientConnection:V HfpClientConnectionService:V bluetooth-a2dp:I Telecom:I AHAL_HFP_QTI:V AHAL_Bluetooth_QTI:V AHAL_Platform_QTI:V AHAL_Device_QTI:V DeviceHalAidl:V AudioFlingerImpl:V PAL:V AGM:V ACDB:V acdb:V gsl:V GSL:V kv_xml_parser:V tinyalsa:V bt_btm:V bt_btif:V btif_hf_client:V bt_stack:V'
hp=$(head -1 hal)
case "$hp" in ""|*[!0-9]*) ;; *)
 mkfifo halpipe || exit 1
 awk '
 /AHAL_HFP_QTI: start_hfp HFP start enter/{t=$4;n=0}
 t && $4==t && $6~/^(AGM|PAL|gsl|GSL|ACDB|AHAL_HFP_QTI|kv_xml_parser):?$/ && ++n<=14000 {
   if(tolower($0)~/address|uuid|phone|caller|tel:|contact|token=|number=|[a-f0-9][a-f0-9]:[a-f0-9][a-f0-9]:[a-f0-9][a-f0-9]:/) next
   if(++total<=25000) print substr($0,1,460)
   if(/AHAL_HFP_QTI: hfp_set_parameters Exit/)t=""
 }' <halpipe >report/hal.log &
 halparse=$!
 /system/bin/logcat -b main -b system -v threadtime --pid="$hp" -T 1 "*:V" </dev/null >halpipe &
 halread=$!
 ;; esac
mkfifo livepipe || exit 1
awk -v live=1 -v events=report/live.events -f log.awk <livepipe >report/live.log &
parser=$!
/system/bin/logcat -b main -b system -v threadtime -T 1 $logs '*:S' </dev/null >livepipe &
lp=$!
(timeout 22 /system/bin/logcat -d -b main -b system -v threadtime $logs '*:S' </dev/null | awk -v live=0 -v events=report/history.events -f log.awk >report/history.log) &
hist=$!
collect &
collector=$!
snapshots before &
snap=$!
finish=0
trap 'finish=1' INT
echo "HAZIR • Bluetooth’u aç, HFP Test ile POCO’yu bağla. 15 Pro’da POCO hattıyla ara. Önce düşük sesle ve kulağından uzakta dene. Ses gelmezse hoparlörü aç, beklet ve HFP Test ile sürdür."
echo "15–20 sn dinle, aramayı bitir ve Termux’a dön. Otomatik biter. Erken rapor için Ctrl+C."
start=$(now);phase=0;stopat=0;doneat=0;nextsample=6
while [ "$finish" = 0 ];do
 elapsed=$(( $(now)-start ))
 [ "$elapsed" -lt 240 ] || break
 if ! kill -0 "$lp" 2>/dev/null;then stage "logcat stopped"; break;fi
 if [ "$elapsed" -ge "$nextsample" ] && ! kill -0 "$snap" 2>/dev/null;then
   wait "$snap";snapshots "t$elapsed" & snap=$!
   nextsample=$((elapsed+8))
 fi
 if [ "$phase" = 0 ] && grep -qE 'REJECT|ACCEPT|START|SCO_ON|HELD' signal;then
   phase=1;stage activity
   if ! kill -0 "$snap" 2>/dev/null;then wait "$snap";snapshots first & snap=$!;fi
 fi
 if [ "$phase" -lt 2 ] && grep -qE 'START|SCO_ON|FAIL_' signal;then
   phase=2;stage "HFP attempt"
   echo "HFP denemesi algılandı. Aramayı normal şekilde bitir."
   wait "$snap";snapshots active & snap=$!
   nextsample=$((elapsed+5))
   doneat=$((elapsed+55))
 fi
 if [ "$phase" = 2 ];then
   last=$(grep -E 'SCO_ON|START|SCO_OFF|ENDCALL' signal |tail -1)
   case "$last" in SCO_OFF|ENDCALL) [ "$stopat" -gt 0 ] || stopat=$((elapsed+9));; *) stopat=0;;esac
   if [ "$stopat" -gt 0 ] && [ "$elapsed" -ge "$stopat" ];then break;fi
   [ "$elapsed" -lt "$doneat" ] || break
 fi
 sleep 1
done
trap '' INT
stage "end phase=$phase"
echo "Rapor paketleniyor…"
if [ -n "$halread" ];then kill "$halread" 2>/dev/null;wait "$halread";halread=;wait "$halparse";halparse=;fi
kill "$lp" 2>/dev/null;wait "$lp";lp=
wait "$parser";parser=
wait "$hist";hist=
wait "$snap";snap=
wait "$collector";collector=
snapshots after
timeout 6 /system/bin/dmesg | grep -iE 'cs35l43|adsp_sleepmon|btfm|sco_rx|sco_tx|bt_sco|asoc:|snd_soc|agm:|audio.*pcm|pcm.*fail|audioreach|audio.*dsp' |grep -viE 'avc:|denied|addr=|tel:|[[:xdigit:]]{2}:[[:xdigit:]]{2}:' |tail -350 >report/kernel
awk -f summary.awk report/live.events >report/SONUC.txt
awk -f summary.awk report/history.events >report/ONCEKI.txt
grep -Ei 'not found|denied|invalid|failed|can.t open|error|timed out|syntax|no such|permission' diagnostic-errors |cut -c1-180|sort -u|head -50 >report/tools
if [ -f report/hal.log ];then
 awk '
 /start_hfp HFP start enter/{a=0;ok=0;fail=0;seq=""}
 /GKV Alias /{split($0,b,"GKV Alias ");split(b[2],c," ");a=c[1];seq=seq " " a}
 /graph_start:.*exit, ret 0/{ok++}
 /graph_start failed -131/{fail++}
 END{ print "Ses yolları",seq; print "Başarılı grafik başlangıcı",ok+0,"| -131",fail+0
 if(seq~/ 928 (22 192|929 932)/) print "BT ve mikrofon ayrı açılıp birleştirildi."
 else print "Ayrı açılış sırası doğrulanamadı."
 }' report/hal.log >>report/SONUC.txt
fi
cat report/SONUC.txt
if ! tar -czf pack.tgz report || ! gzip -t pack.tgz;then echo "Paketleme hatası. Boş alanı kontrol et.";exit 1;fi
if cp pack.tgz "$out/$name" && cmp -s pack.tgz "$out/$name";then
 echo "HAZIR • Download/$name"
 echo "Arşivi özel tut. Paylaşmadan önce kişisel verileri kontrol et."
else
 echo "Yazılamadı. Alternatif konum deneniyor."
 if cp pack.tgz "/sdcard/$name" && cmp -s pack.tgz "/sdcard/$name";then echo "Dosya /sdcard/$name";else echo "Depolama hatası";fi
fi
