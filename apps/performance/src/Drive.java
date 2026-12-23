package tr.ma.performans131;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.graphics.Bitmap;
import android.location.*;
import android.media.*;
import android.media.session.*;
import android.media.audiofx.Visualizer;
import android.os.*;
import android.provider.Settings;
import android.speech.*;
import android.webkit.JavascriptInterface;
import org.json.*;
import java.io.*;
import java.util.*;

public final class Drive implements LocationListener {
 final Main m;
 final SharedPreferences prefs;
 final AudioManager audio;
 final LocationManager loc;
 final String mic="android.permission.RECORD_AUDIO",fine="android.permission.ACCESS_FINE_LOCATION";
 boolean watch=false,needGps=false,needFFT=false,blocked=false,listening=false;

 Visualizer vis;
 byte[] fft,wave;
 Bands bands;

 boolean missing;
 int failures;
 int tick=0;
 SpeechRecognizer sr;
 Drive(Main a){
  m=a;prefs=a.getSharedPreferences("car",0);audio=m.getSystemService(AudioManager.class);loc=m.getSystemService(LocationManager.class);
 }
 boolean granted(String s){return m.checkSelfPermission(s)==0;}
 void alert(String s){m.toast(s);}
 void emit(String s){m.js(s);}
 void safe(Runnable fn){m.h.post(()->{if(m.isDestroyed())return;try{fn.run();}catch(Exception e){alert("Android bu işlemi desteklemiyor veya izin eksik.");}});}
 @JavascriptInterface public String data(){return prefs.getString("data","{}");}
 @JavascriptInterface public void save(String s){if(s.length()<40000)prefs.edit().putString("data",s).apply();}
 @JavascriptInterface public void brightness(boolean wake,boolean low){safe(()->{
  android.view.WindowManager.LayoutParams p=m.getWindow().getAttributes();
  if(!m.plus.light)p.screenBrightness=low?0.18f:-1f;m.getWindow().setAttributes(p);m.w.setKeepScreenOn(wake);
 });}
 @JavascriptInterface public void sources(boolean gps,boolean spectrum){safe(()->{
  needGps=gps&&!m.demo;needFFT=spectrum;retried=false;blocked=false;refresh();report();
 });}
 @JavascriptInterface public void permissions(String tag){safe(()->{
  if(tag.equals("gps")){if(!granted(fine))m.requestPermissions(new String[]{"android.permission.ACCESS_COARSE_LOCATION",fine},31);
    else if(!loc.isProviderEnabled("gps"))m.startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));}
  if(tag.equals("sound")&&!granted(mic))m.requestPermissions(new String[]{mic},32);
  if(tag.equals("post")&&Build.VERSION.SDK_INT>=33&&!granted("android.permission.POST_NOTIFICATIONS"))m.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},33);
  if(tag.equals("cover"))m.startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
  if(tag.equals("overlay"))m.startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:"+m.getPackageName())));
 });}
 @JavascriptInterface public void list(){safe(()->{
  JSONArray arr=new JSONArray();
  if(granted(m.permission)){
   BluetoothAdapter a=m.getSystemService(BluetoothManager.class).getAdapter();
   if(a!=null)for(BluetoothDevice d:a.getBondedDevices())arr.put(new JSONArray().put(d.getAddress()).put(d.getName()));
  }
  emit("paired("+arr+","+JSONObject.quote(prefs.getString("address",""))+","+Settings.canDrawOverlays(m)+","+m.getSystemService(NotificationManager.class).areNotificationsEnabled()+")");
 });}
 @JavascriptInterface public void automatic(String addr,boolean launch,boolean exit){
  if(addr.isEmpty()||android.bluetooth.BluetoothAdapter.checkBluetoothAddress(addr))prefs.edit().putString("address",addr).putBoolean("launch",launch).putBoolean("exit",exit).apply();
 }
 void refresh(){
  if(!m.active||!m.loaded)return;
  if(needGps&&granted(fine)&&!watch)try{loc.requestLocationUpdates(LocationManager.GPS_PROVIDER,500,0,this,Looper.getMainLooper());watch=true;}catch(Exception e){alert("GPS kullanılamıyor");}
  if(!needGps&&watch){loc.removeUpdates(this);watch=false;}
  if((!needFFT&&!smart)||m.job!=null||listening)release();
  else if(!blocked&&vis==null&&recorder==null&&granted(mic))try{startCapture();}
  catch(Throwable t){release();liveError();blocked=true;alert(useMic?"Mikrofon açılamadı":"Ses çıkışı alınamadı. Spektruma dokun.");}
 }
 boolean smart;
 Live live;
 @JavascriptInterface public void live(boolean on){safe(()->{
  if(on&&(!m.active||!m.ready||m.demo||!granted(mic)||listening||m.job!=null)){emit("liveFailed()");return;}
  smart=on;release();blocked=false;refresh();report();
 });}
 void liveError(){if(smart){smart=false;emit("liveFailed()");}}
 boolean useMic=false,callbacks=false;
 AudioRecord recorder;
 short[] raw=new short[4096];
 long signalAt,callbackAt;
 boolean retried;
 int prevHash;
 @JavascriptInterface public void sourceMic(boolean on){safe(()->{
  useMic=on;release();blocked=false;
  if(on&&!granted(mic))permissions("sound");
  refresh();report();
 });}
 void startCapture(){
  signalAt=SystemClock.elapsedRealtime();callbackAt=0;missing=false;failures=prevHash=0;
  if(useMic||smart){
   int rate=16000,format=AudioFormat.ENCODING_PCM_16BIT,ch=AudioFormat.CHANNEL_IN_MONO;
   int size=AudioRecord.getMinBufferSize(rate,ch,format);
   if(size<1)throw new IllegalStateException();
   recorder=new AudioRecord(smart?MediaRecorder.AudioSource.VOICE_RECOGNITION:MediaRecorder.AudioSource.MIC,rate,ch,format,Math.max(8192,size*2));
   if(recorder.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException();
   if(smart){
    for(AudioDeviceInfo a:audio.getDevices(AudioManager.GET_DEVICES_INPUTS))
     if(a.getType()==AudioDeviceInfo.TYPE_BUILTIN_MIC){recorder.setPreferredDevice(a);break;}
    live=new Live();
   }
   recorder.startRecording();
   if(recorder.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException();
   wave=new byte[1024];bands=new Bands(1024);
   return;
  }
  vis=new Visualizer(0);
  int n=Math.min(1024,Visualizer.getCaptureSizeRange()[1]);
  if(vis.setCaptureSize(n)!=Visualizer.SUCCESS)throw new IllegalStateException();
  fft=new byte[n];wave=new byte[n];bands=new Bands(n);
  try{
   vis.setScalingMode(Visualizer.SCALING_MODE_NORMALIZED);
   callbacks=vis.setDataCaptureListener(new Visualizer.OnDataCaptureListener(){
    public void onFftDataCapture(Visualizer v,byte[] d,int r){}
    public void onWaveFormDataCapture(Visualizer v,byte[] d,int r){
     if(v!=vis||!m.active||!needFFT||d==null||d.length!=wave.length)return;
     callbackAt=SystemClock.elapsedRealtime();
     try{if(bands.read(d,true))publish();else if(callbackAt-signalAt>250)poll();}catch(RuntimeException e){callbacks=false;}
    }
   },Math.min(16000,Visualizer.getMaxCaptureRate()),true,false)==Visualizer.SUCCESS;
  }catch(Exception ignored){callbacks=false;}
  if(vis.setEnabled(true)!=0)throw new IllegalStateException();
 }
 void release(){if(live!=null){live.close();live=null;}
  if(vis!=null){Visualizer old=vis;vis=null;try{old.setEnabled(false);old.setDataCaptureListener(null,0,false,false);}catch(Throwable ignored){}try{old.release();}catch(Throwable ignored){}}
  if(recorder!=null){try{recorder.stop();}catch(Exception ignored){}recorder.release();recorder=null;Arrays.fill(raw,(short)0);}
  missing=false;callbacks=false;
 }
 void publish(){
  int hash=Arrays.hashCode(bands.levels);
  if(hash!=prevHash){signalAt=SystemClock.elapsedRealtime();prevHash=hash;missing=false;}
  emit("phoneSpectrum("+Arrays.toString(bands.levels)+")");
 }
 void poll(){
  if(vis==null)return;
  boolean ok=vis.getFft(fft)==Visualizer.SUCCESS;
  if(!ok||!bands.read(fft,false)){
   if(vis.getWaveForm(wave)==Visualizer.SUCCESS){ok=true;bands.read(wave,true);}
   else Arrays.fill(bands.levels,0);
  }
  if(ok)failures=0;
  else if(++failures>=6){release();liveError();blocked=true;report();return;}
  publish();
 }
 void spectrum(){
  long now=SystemClock.elapsedRealtime();
  if(recorder!=null){
   int n=recorder.read(raw,0,raw.length,AudioRecord.READ_NON_BLOCKING);
   if(n<0)throw new IllegalStateException();
   if(n>0){
    int count=Math.min(n,wave.length),peak=0;
    for(int j=n-count;j<n;j++)peak=Math.max(peak,Math.abs((int)raw[j]));
    double gain=110.0/Math.max(350,peak);
    System.arraycopy(wave,count,wave,0,wave.length-count);
    for(int j=0;j<count;j++)wave[wave.length-count+j]=(byte)(128+raw[n-count+j]*gain);
    bands.read(wave,true);publish();
    if(live!=null){
     AudioDeviceInfo route=recorder.getRoutedDevice();
     if(route==null||route.getType()!=AudioDeviceInfo.TYPE_BUILTIN_MIC||!audio.isBluetoothA2dpOn()||audio.getMode()!=AudioManager.MODE_NORMAL)throw new IllegalStateException();
     live.accept(this,raw,n);
    }
   }
  }else if(vis!=null&&(!callbacks||now-callbackAt>220||now-signalAt>700))poll();
  missing=(useMic||audio.isMusicActive())&&now-signalAt>2600;
  if(missing&&!smart&&!useMic&&!retried&&vis!=null){
   retried=true;release();refresh();
  }
 }
 void resume(){m.h.removeCallbacks(loop);tick=0;retried=false;blocked=false;loop.run();if(!m.demo)m.getSystemService(NotificationManager.class).cancel(Connect.ID);}
 void pause(){smart=false;
  m.h.removeCallbacks(loop);if(watch){loc.removeUpdates(this);watch=false;}
  release();if(sr!=null){sr.cancel();sr.destroy();sr=null;}listening=false;
  if(!m.demo)emit("suspendDrive()");
 }
 public void onStatusChanged(String provider,int status,Bundle extras){}
 public void onProviderEnabled(String provider){}
 public void onProviderDisabled(String provider){if(m.active)emit("lost()");}
 public void onLocationChanged(Location l){
  if(!m.active||!l.hasAccuracy()||l.getAccuracy()>35||SystemClock.elapsedRealtime()-l.getElapsedRealtimeNanos()/1000000L>3000)return;
  if(m.plus.p.getBoolean("parking",false)){
   long now=System.currentTimeMillis();
   m.plus.p.edit().putString("last",l.getLatitude()+","+l.getLongitude()+","+now).putLong("time",now).apply();
  }
  emit("coordinate("+l.getLatitude()+","+l.getLongitude()+")");
  if(!l.hasSpeed())return;
  if(l.hasSpeedAccuracy()&&l.getSpeedAccuracyMetersPerSecond()>3)return;
  float k=l.getSpeed()*3.6f;
  if(k>=0&&k<350)emit("fix("+k+","+(l.getElapsedRealtimeNanos()/1000000L)+")");
 }
 void media(){
  Now now=Now.current;
  boolean allowed=now!=null;
  boolean play=audio.isMusicActive();
  boolean nav=allowed&&now.navigation();
  emit("pulse("+play+","+nav+","+allowed+","+granted(fine)+","+granted(mic)+","+(vis!=null)+")");
 }
 void report(){
  emit("fftInfo("+granted(mic)+","+(vis!=null||recorder!=null)+","+missing+","+(useMic||smart)+")");
 }
 Runnable loop=new Runnable(){public void run(){
  if(!m.active||!m.loaded)return;
  try{if(tick++%10==0){refresh();if(!m.demo)media();report();}if(vis!=null||recorder!=null)spectrum();}
  catch(Throwable t){release();liveError();blocked=true;}
  m.h.postDelayed(this,recorder!=null?60:vis!=null?85:240);
 }};
 long motorAt=-5000;
 @JavascriptInterface public void engine(){safe(()->{
  if(!m.active||m.job!=null||audio.isMusicActive()||SystemClock.elapsedRealtime()-motorAt<2500)return;
  motorAt=SystemClock.elapsedRealtime();
  try(android.content.res.AssetFileDescriptor a=m.getAssets().openFd("ignition.wav")){
   MediaPlayer mp=new MediaPlayer();mp.setDataSource(a.getFileDescriptor(),a.getStartOffset(),a.getLength());
   mp.setVolume(.32f,.32f);mp.setOnCompletionListener(x->x.release());mp.setOnErrorListener((x,i,j)->{x.release();return true;});
   mp.setOnPreparedListener(x->{if(m.active)x.start();else x.release();});mp.prepareAsync();
  }catch(Exception ignored){}
 });}
 @JavascriptInterface public void speak(){safe(()->{
  if(smart||m.job!=null){alert("Önce ses analizini durdur");return;}if(!granted(mic)){permissions("sound");return;}
  if(m.job!=null||listening||!m.active)return;
  boolean local=Build.VERSION.SDK_INT>=31&&Modern.V31.local(m);
  if(!SpeechRecognizer.isRecognitionAvailable(m)&&!local){alert("Telefonda konuşma tanıma servisi yok.");return;}
  release();
  if(sr!=null)sr.destroy();
  sr=local?Modern.V31.speech(m):SpeechRecognizer.createSpeechRecognizer(m);
  sr.setRecognitionListener(new RecognitionListener(){
   public void onReadyForSpeech(Bundle b){alert("Dinliyorum…");}
   public void onBeginningOfSpeech(){}public void onRmsChanged(float v){}public void onBufferReceived(byte[] b){}public void onEndOfSpeech(){}
   public void onPartialResults(Bundle b){}public void onEvent(int n,Bundle b){}
   public void onError(int n){listening=false;alert(n==13||n==12?"Türkçe ses paketini yükle.":"Komut alınamadı · "+n);}
   public void onResults(Bundle b){listening=false;ArrayList<String> r=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);if(m.active&&r!=null&&!r.isEmpty())emit("voice("+JSONObject.quote(r.get(0))+")");}
  });
  Intent in=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"tr-TR").putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
  sr.startListening(in);listening=true;
 });}
}
