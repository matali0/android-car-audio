package tr.ma.performans131;
import android.media.AudioManager;
import android.webkit.JavascriptInterface;

public final class PhoneVolume implements Runnable {
 final Main m;
 final AudioManager a;
 final int stream=AudioManager.STREAM_MUSIC;
 int last=-1,max=-1;
 PhoneVolume(Main owner){
  m=owner;a=m.getSystemService(AudioManager.class);
  m.setVolumeControlStream(stream);
 }
 void start(){stop();last=max=-1;run();}
 void stop(){m.h.removeCallbacks(this);}
 public void run(){
  if((!m.active&&!m.syncing)||!m.loaded)return;
  try{
   int lim=a.getStreamMaxVolume(stream),value=a.getStreamVolume(stream);
   if(lim>0&&(value!=last||lim!=max)){
    max=lim;last=value;
    m.js("mediaLevel("+value+","+lim+")");
   }
  }catch(Exception ignored){}
  m.h.postDelayed(this,m.active?120:220);
 }
 volatile String activeScale="";
 volatile int[] keys;
 @JavascriptInterface public String loadScale(){return m.getSharedPreferences("audio",0).getString("level45","");}
 @JavascriptInterface public void saveScale(String v){if(v.length()<1500)m.getSharedPreferences("audio",0).edit().putString("level45",v).apply();}
 @JavascriptInterface public void publishScale(String v){
  if(v.equals(activeScale))return;
  int[] table=null;
  if(!v.isEmpty())try{
   org.json.JSONArray t=new org.json.JSONObject(v).getJSONArray("t");
   table=new int[101];
   for(int i=0;i<=100;i++)table[i]=t.getInt(i);
  }catch(Exception ignored){table=null;v="";}
  keys=table;activeScale=v;
 }
 @JavascriptInterface public int current(){return a.getStreamVolume(stream);}
 @JavascriptInterface public void set(int value){
  long generation=m.testGeneration;
  m.h.post(()->{
   if(generation!=m.testGeneration||(!m.active&&!m.syncing)||!m.loaded||m.changing||(!m.demo&&!m.ready)||value<0||value>max)return;
   try{
    if(a.getStreamMaxVolume(stream)!=max)return;
    if(a.getStreamVolume(stream)!=value)a.setStreamVolume(stream,value,0);
    last=a.getStreamVolume(stream);
    if(last!=value){m.js("volumeLimit("+last+","+value+")");}
   }catch(Exception e){last=-1;m.toast("Telefon ses ayarına izin vermedi");}
  });
 }
}
