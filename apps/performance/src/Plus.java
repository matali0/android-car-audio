package tr.ma.performans131;
import android.content.*;
import android.hardware.*;
import android.os.*;
import android.net.*;
import android.webkit.JavascriptInterface;
import android.media.*;
import android.media.session.*;
import android.view.*;
import java.net.*;
import java.io.*;
import org.json.*;
import java.util.concurrent.*;
public final class Plus implements SensorEventListener {
 final Main m; final SensorManager sensors; final SharedPreferences p;
 final ExecutorService pool=Executors.newSingleThreadExecutor();
 volatile boolean light,cockpit; long lastG,lastLux; float lux=-1;
 volatile int requestId;
 Plus(Main a){m=a;sensors=m.getSystemService(SensorManager.class);p=m.getSharedPreferences(m.demo?"testRoad":"road",0);}
 void update(){
  sensors.unregisterListener(this);
  if(!m.active)return;
  if(light)listen(Sensor.TYPE_LIGHT);
  if(cockpit&&!m.demo)listen(Sensor.TYPE_LINEAR_ACCELERATION);
 }
 void listen(int type){
  Sensor s=sensors.getDefaultSensor(type);
  if(s==null||!sensors.registerListener(this,s,SensorManager.SENSOR_DELAY_UI))m.toast(type==5?"Işık sensörü bulunamadı":"İvme sensörü bulunamadı");
 }
 public void onAccuracyChanged(Sensor s,int n){}
 public void onSensorChanged(SensorEvent e){
  if(!m.active)return;
  if(e.sensor.getType()==Sensor.TYPE_LIGHT){
   lux=e.values[0];if(light)applyLight();
  }else if(e.timestamp-lastG>90000000L){
   lastG=e.timestamp;double a=0;for(float v:e.values)a+=v*v;
   m.js("accel("+Math.sqrt(a)/9.80665+")");
  }
 }
 void applyLight(){
  if(!light||lux<0)return;
  WindowManager.LayoutParams w=m.getWindow().getAttributes();
  float n=(float)Math.min(1,.12+.092*Math.log1p(lux));
  if(Math.abs(w.screenBrightness-n)>.035){w.screenBrightness=n;m.getWindow().setAttributes(w);}
 }
 @JavascriptInterface public void sensors(boolean l,boolean c){m.h.post(()->{
  if(light&&!l){WindowManager.LayoutParams w=m.getWindow().getAttributes();w.screenBrightness=-1;m.getWindow().setAttributes(w);}
  light=l;cockpit=c;update();applyLight();m.applyBars();
 });}
 @JavascriptInterface public void click(){m.h.post(()->m.w.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK));}
 @JavascriptInterface public String history(){return p.getString("history","[]");}
 @JavascriptInterface public void saveHistory(String s){if(s.length()<1500000)p.edit().putString("history",s).apply();}
 @JavascriptInterface public void parking(boolean on){
  SharedPreferences.Editor ed=p.edit().putBoolean("parking",on);if(!on)ed.remove("last");ed.apply();
 }
 static void park(Context c){
  SharedPreferences p=c.getSharedPreferences("road",0);
  if(p.getBoolean("parking",false)&&p.contains("last")&&System.currentTimeMillis()-p.getLong("time",0)<180000)
   p.edit().putString("park",p.getString("last","")).remove("last").apply();
 }
 @JavascriptInterface public String spot(){return p.getString("park","");}
 @JavascriptInterface public void clearSpot(){p.edit().remove("park").remove("last").apply();}
 @JavascriptInterface public void map(double x,double y){if(!m.demo&&Math.abs(x)<=90&&Math.abs(y)<=180)m.drive.safe(()->{
  String point=x+","+y;m.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:"+point+"?q="+point)));
 });}
 @JavascriptInterface public void seek(long pos,int id){m.h.post(()->{
  Tracks t=m.tracks;if(id!=t.serial||!m.active||t.current==null)return;
  try{PlaybackState s=t.current.getPlaybackState();
   if(s!=null&&(s.getActions()&PlaybackState.ACTION_SEEK_TO)!=0)t.current.getTransportControls().seekTo(Math.max(0,Math.min(t.length,pos)));
  }catch(Exception e){m.toast("Sarma desteklenmiyor");}
 });}
 @JavascriptInterface public void resumeMusic(){m.h.post(()->{
  if(m.demo||!m.active||!m.ready||m.drive.audio.isMusicActive())return;
  if(Build.VERSION.SDK_INT<28){m.toast("Otomatik çalma için ses cihazı doğrulanamadı");return;}
  for(AudioDeviceInfo d:m.drive.audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)){
   if(d.getType()!=AudioDeviceInfo.TYPE_BLUETOOTH_A2DP||!Modern.V28.address(d).equalsIgnoreCase(m.drive.prefs.getString("address","")))continue;
   for(int i=0;i<2;i++)m.drive.audio.dispatchMediaKeyEvent(new KeyEvent(i,KeyEvent.KEYCODE_MEDIA_PLAY));return;
  }
  m.toast("Otomatik çalma için eşleşmiş müzik cihazını seç");
 });}
 final Runnable status=new Runnable(){public void run(){
  if(!m.active)return;
  try{
   int battery=m.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
   ConnectivityManager cm=m.getSystemService(ConnectivityManager.class);
   NetworkCapabilities nc=cm.getNetworkCapabilities(cm.getActiveNetwork());
   String net=nc==null?"Çevrimdışı":nc.hasTransport(1)?"Wi-Fi":nc.hasTransport(0)?"Mobil":"Ağ";
   android.bluetooth.BluetoothAdapter bt=m.getSystemService(android.bluetooth.BluetoothManager.class).getAdapter();
   m.js("phoneInfo("+battery+",'"+net+"',"+(bt!=null&&m.drive.granted(m.permission)&&bt.isEnabled())+")");
  }catch(Exception ignored){}
  m.h.postDelayed(this,5000);
 }};
 void resume(){update();m.h.removeCallbacks(status);status.run();}
 void pause(){sensors.unregisterListener(this);m.h.removeCallbacks(status);}
 @JavascriptInterface public void lyrics(int id,String title,String artist,int seconds){
  requestId=id;if(title.isEmpty()||artist.isEmpty()||pool.isShutdown())return;
  pool.execute(()->{
   if(requestId!=id)return;
   String result="";HttpURLConnection h=null;
   try{
    h=(HttpURLConnection)new URL("https://lrclib.net/api/search?track_name="+Uri.encode(title)+"&artist_name="+Uri.encode(artist)).openConnection();
    h.setConnectTimeout(6000);h.setReadTimeout(7000);h.setInstanceFollowRedirects(false);h.setRequestProperty("User-Agent","131Performance/Android");
    try(InputStream in=h.getInputStream();ByteArrayOutputStream b=new ByteArrayOutputStream()){
     byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(b.size()>3000000)throw new IOException();b.write(buf,0,n);}
     JSONArray arr=new JSONArray(b.toString("UTF-8"));double best=9;
     for(int j=0;j<arr.length();j++){JSONObject o=arr.getJSONObject(j);if(o.isNull("syncedLyrics"))continue;
      double diff=seconds>0?Math.abs(o.optDouble("duration",0)-seconds):0;
      if(diff<best&&!o.optString("syncedLyrics").isEmpty()){best=diff;result=o.getString("syncedLyrics");}
     }
    }
   }catch(Exception e){result="!";}finally{if(h!=null)h.disconnect();}
   String out=JSONObject.quote(result);
   m.h.post(()->{if(id==requestId&&!m.isDestroyed())m.js("gotLines("+id+","+out+")");});
  });
 }
}
