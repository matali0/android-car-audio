package tr.ma.performans131;
import android.app.*;
import android.bluetooth.*;
import android.os.*;
import android.webkit.*;
import android.view.*;
import android.content.pm.*;
import android.content.Intent;
import android.media.*;
import java.util.*;
import org.json.JSONObject;

public class Main extends Activity {
 PhoneVolume levels; Plus plus; Drive drive;Tracks tracks;
 final Handler h=new Handler(Looper.getMainLooper());
 final String permission=Build.VERSION.SDK_INT>=31?"android.permission.BLUETOOTH_CONNECT":"android.permission.BLUETOOTH";
 String addr;
 WebView w; BluetoothGatt g; BluetoothGattCharacteristic c;
 volatile boolean ready,active;boolean busy,wanted=true,loaded,asked;
 int retries=0;
 ArrayDeque<byte[]> queue=new ArrayDeque<>();
 UUID id(String n){return UUID.fromString("0000"+n+"-0000-1000-8000-00805f9b34fb");}
 void js(String s){if(loaded)w.evaluateJavascript(s,null);}
 void state(String s){js("state("+ready+","+JSONObject.quote(s)+")");}
 void toast(String s){js("msg("+JSONObject.quote(s)+")");}
 boolean fullscreen,demo,changing;
 public class Preview {
  @JavascriptInterface public void editRadio(){h.post(()->{
   if(!active||changing||isFinishing())return;
   if(demo){toast("Önce demo modunu kapat");return;}
   android.widget.EditText input=new android.widget.EditText(Main.this);
   input.setSingleLine(true);input.setHint("AA:BB:CC:DD:EE:FF");input.setText(addr);
   input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
   AlertDialog dialog=new AlertDialog.Builder(Main.this).setTitle("FR2000 BLE adresi")
     .setMessage("Teybin kontrol adresini gir. Silmek için alanı boş bırak.")
     .setView(input).setNegativeButton("İptal",null).setPositiveButton("Kaydet",null).show();
   dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
    String value=input.getText().toString().trim().toUpperCase(Locale.ROOT).replace('-',':');
    if(!value.isEmpty()&&!BluetoothAdapter.checkBluetoothAddress(value)){
     input.setError("AA:BB:CC:DD:EE:FF biçimini kullan");return;
    }
    dialog.dismiss();wanted=false;close();addr=value;
    getSharedPreferences("radio",0).edit().putString("ble",addr).apply();
    retries=0;asked=false;wanted=!addr.isEmpty();
    if(wanted)start();else state("Adres silindi");
   });
  });}
  @JavascriptInterface public void launcher(){h.post(()->{if(active)startActivity(new Intent(Main.this,Home.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));});}
  @JavascriptInterface public void microphone(boolean on){drive.sourceMic(on);}
  @JavascriptInterface public void spectrumOn(boolean on){if(demo)drive.sources(false,on);}
  @JavascriptInterface public void soundPermission(){if(demo)drive.permissions("sound");}
  @JavascriptInterface public String appVersion(){
   try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}
   catch(PackageManager.NameNotFoundException e){return "";}
  }
  @JavascriptInterface public void media(int key){if(demo)new Link().media(key);}
  @JavascriptInterface public boolean musicActive(){return demo&&getSystemService(AudioManager.class).isMusicActive();}
  @JavascriptInterface public void access(){drive.permissions("cover");}
  @JavascriptInterface public boolean enabled(){return demo;}
  @JavascriptInterface public void switchMode(){h.post(()->{
    if(changing||isDestroyed())return;
    changing=true;wanted=false;close();
    getSharedPreferences("display",0).edit().putBoolean("demo",!demo).apply();
    recreate();
  });}
  @JavascriptInterface public void rotate(int n){new Link().orientation(n);}
  @JavascriptInterface public void full(){new Link().toggleFullscreen();}
  @JavascriptInterface public String read(String k){return getSharedPreferences("sandbox21",0).getString(k,"");}
  @JavascriptInterface public void write(String k,String v){if(k.length()<24&&v.length()<40000)getSharedPreferences("sandbox21",0).edit().putString(k,v).apply();}
 }
 void applyBars(){
  if(Build.VERSION.SDK_INT<30){
   getWindow().getDecorView().setSystemUiVisibility(fullscreen||plus!=null&&plus.cockpit?View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:View.SYSTEM_UI_FLAG_VISIBLE);
   return;
  }
  Modern.V30.bars(getWindow(),fullscreen||plus!=null&&plus.cockpit);
 }
 @Override public void onWindowFocusChanged(boolean focus){
  super.onWindowFocusChanged(focus);if(focus&&(fullscreen||plus!=null&&plus.cockpit))applyBars();
 }
 @Override public void onConfigurationChanged(android.content.res.Configuration cfg){
  super.onConfigurationChanged(cfg);if(fullscreen||plus!=null&&plus.cockpit)w.post(this::applyBars);
 }
 protected void onCreate(Bundle b){
  super.onCreate(b);
  addr=getSharedPreferences("radio",0).getString("ble","@RADIO_MAC@");
  demo=getSharedPreferences("display",0).getBoolean("demo",false);
  fullscreen=getSharedPreferences("display",0).getBoolean("fullscreen",false);
  w=new WebView(this);w.setBackgroundColor(0xff101114);

  android.widget.FrameLayout box=new android.widget.FrameLayout(this);
  box.addView(w);if(Build.VERSION.SDK_INT>=30)Modern.V30.setup(this,box);
  setContentView(box);if(fullscreen)applyBars();
  WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);
  levels=new PhoneVolume(this);w.addJavascriptInterface(levels,"PhoneLevel");tracks=new Tracks(this);drive=new Drive(this);plus=new Plus(this);w.addJavascriptInterface(plus,"Plus");Connect.owner=new java.lang.ref.WeakReference<>(this);w.addJavascriptInterface(new Preview(),"Preview");if(!demo)w.addJavascriptInterface(drive,"Car");
  if(!demo)w.addJavascriptInterface(new Link(),"Radio");
  w.setWebViewClient(new WebViewClient(){
    public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
    public void onPageFinished(WebView v,String url){loaded=true;levels.start();tracks.start();plus.resume();drive.resume();js("showFull("+fullscreen+")");start();}
  });
  w.loadUrl("file:///android_asset/index.html");
 }
 public boolean dispatchKeyEvent(KeyEvent e){
  if((testFocus!=null||counting)&&(e.getKeyCode()==24||e.getKeyCode()==25)){
   if(e.getAction()==KeyEvent.ACTION_DOWN)interruptTest();return true;
  }
  return (levels!=null&&VolumeService.adjust(levels.a,e))||super.dispatchKeyEvent(e);
 }
 boolean syncing;
 void beginSync(){
  if(syncing||demo||!ready||!active)return;
  try{startForegroundService(new Intent(this,VolumeService.class));syncing=true;}
  catch(Exception ex){toast("Arka plan ses eşleme başlatılamadı");}
 }
 protected void onResume(){super.onResume();active=true;beginSync();levels.start();tracks.start();plus.resume();drive.resume();if(demo)js("demoResume()");if(loaded&&wanted&&g==null)start();}
 protected void onPause(){interruptTest();js("smartPause()");if(demo||!syncing)levels.stop();js("drag=false");plus.pause();tracks.pause();drive.pause();if(demo)js("demoPause()");stopCabin();active=false;js("stopFX()");super.onPause();}
 protected void onStop(){super.onStop();if(!syncing&&g!=null){close();state("Beklemede");}}
 protected void onDestroy(){levels.stop();plus.pool.shutdownNow();tracks.destroy();loaded=false;close();h.removeCallbacksAndMessages(null);w.destroy();super.onDestroy();}
 public void onBackPressed(){w.evaluateJavascript("back()",v->{if(!"true".equals(v))finish();});}
 public void onRequestPermissionsResult(int r,String[] p,int[] x){super.onRequestPermissionsResult(r,p,x);if(r>=31){drive.refresh();return;}if(r==2){js("eqFail("+(x.length>0&&x[0]==0?"'İzin verildi. Ölçümü başlatabilirsin.'":"'Ölçüm için mikrofon izni gerekiyor.'")+")");return;}if(r==1){if(x.length>0&&x[0]==0)start();else state("Yakındaki cihazlara izin ver");}}
 Runnable timeout=()->fail("Bağlantı zaman aşımı");
 Runnable retry=()->start();
 void close(){interruptTest();levels.publishScale("");stopCabin();
  if(syncing){syncing=false;stopService(new Intent(this,VolumeService.class));}
  if(!active)levels.stop();
  h.removeCallbacks(timeout);h.removeCallbacks(retry);queue.clear();ready=busy=false;c=null;
  BluetoothGatt old=g;g=null;if(old!=null)try{old.disconnect();old.close();}catch(Exception ignored){}
 }
 void fail(String s){close();state(s);if(active&&wanted&&retries++<2)h.postDelayed(retry,2500);}
 void start(){
  if(demo||changing||!active||!wanted||g!=null||!loaded)return;
  if(addr.isEmpty()){state("Menüden teyp adresini gir");return;}
  h.removeCallbacks(retry);
  if(checkSelfPermission(permission)!=PackageManager.PERMISSION_GRANTED){
   state("Yakındaki cihazlara izin ver");
   if(!asked){asked=true;requestPermissions(new String[]{permission},1);}return;
  }
  try{
   BluetoothAdapter a=getSystemService(BluetoothManager.class).getAdapter();
   if(a==null||!a.isEnabled()){state("Bluetooth kapalı");return;}
   state("Bağlanıyor…");
    BluetoothDevice target=(Build.VERSION.SDK_INT>=33&&retries==1)?Modern.V33.device(a,addr):a.getRemoteDevice(addr);
   g=target.connectGatt(this,false,cb,BluetoothDevice.TRANSPORT_LE);
   h.postDelayed(timeout,12000);
  }catch(Exception e){fail("Bağlantı kurulamadı");}
 }
 void init(BluetoothGatt x){
  BluetoothGattService svc=x.getService(id("fff0"));c=svc==null?null:svc.getCharacteristic(id("fff1"));
  if(c==null||(c.getProperties()&12)==0){fail("FFF1 yazma desteği yok");return;}
  try{
   BluetoothGattDescriptor d=c.getDescriptor(id("2902"));
   if(x.setCharacteristicNotification(c,true)&&d!=null){
    d.setValue((c.getProperties()&16)!=0?BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE:BluetoothGattDescriptor.ENABLE_INDICATION_VALUE);
    if(x.writeDescriptor(d))return;
   }
  }catch(Exception ignored){}
  connected(false);
 }
 void connected(boolean notify){
  h.removeCallbacks(timeout);ready=true;retries=0;beginSync();state(notify?"Bağlı":"Bağlı · Bildirim yok");
  enqueue(new byte[]{1,3});
 }
 void enqueue(byte[] p){
  if(!ready)return;
  if(p[0]==4&&p[1]==3)queue.removeIf(a->a[0]==4&&a[1]==3);
  if(queue.size()<12)queue.add(p);pump();
 }
 void pump(){
  if(!ready||busy||queue.isEmpty())return;
  byte[] p=queue.remove();busy=true;
  try{
   c.setWriteType((c.getProperties()&8)!=0?2:1);c.setValue(p);
   if(g.writeCharacteristic(c)){h.postDelayed(timeout,4000);return;}
  }catch(Exception ignored){}
  fail("Komut iletilemedi");
 }
 final BluetoothGattCallback cb=new BluetoothGattCallback(){
  public void onConnectionStateChange(BluetoothGatt x,int s,int n){h.post(()->{
   if(x!=g)return;
   if(s!=0||n==0){if(ready&&n==0)Plus.park(Main.this);fail("Bağlantı kesildi · "+s);return;}
   try{if(n==2){state("Servisler okunuyor…");if(!x.discoverServices())fail("Servis hatası");}}catch(Exception e){fail("İzin gerekli");}
  });}
  public void onServicesDiscovered(BluetoothGatt x,int s){h.post(()->{if(x==g){if(s==0)init(x);else fail("Servis hatası "+s);}});}
  public void onDescriptorWrite(BluetoothGatt x,BluetoothGattDescriptor d,int s){h.post(()->{if(x==g&&!ready)connected(s==0);});}
  public void onCharacteristicWrite(BluetoothGatt x,BluetoothGattCharacteristic ch,int s){h.post(()->{
   if(x!=g)return;h.removeCallbacks(timeout);
   if(s!=0){fail("Yazma hatası "+s);return;}
   h.postDelayed(()->{if(x==g){busy=false;pump();}},65);
  });}
  public void onCharacteristicChanged(BluetoothGatt x,BluetoothGattCharacteristic ch){receive(x,ch,ch.getValue());}
  public void onCharacteristicChanged(BluetoothGatt x,BluetoothGattCharacteristic ch,byte[] v){receive(x,ch,v);}
  void receive(BluetoothGatt x,BluetoothGattCharacteristic ch,byte[] v){
   if(v==null||!ch.getUuid().equals(id("fff1")))return;
   int[] values=new int[v.length];for(int i=0;i<v.length;i++)values[i]=v[i]&255;
   h.post(()->{if(g==x)js("rx("+Arrays.toString(values)+")");});
  }
 };
 Cabin job;
 void stopCabin(){
  if(job!=null){job.cancel=true;job=null;js("eqFail('Ölçüm durduruldu.')");}
 }
 void measure(boolean scan){
  if(!ready||!active||job!=null){js("eqFail('Teyp hazır değil.')");return;}
  if(checkSelfPermission("android.permission.RECORD_AUDIO")!=0){
   requestPermissions(new String[]{"android.permission.RECORD_AUDIO"},2);return;
  }
  drive.release();job=new Cabin(this);job.scan=scan;new Thread(job,"CabinEQ").start();
 }
 volatile AudioFocusRequest testFocus;
 volatile long testGeneration;
 volatile int testStart=-1;
 volatile boolean counting;boolean wasAwake;
 final Runnable testTimeout=()->interruptTest();
 void releaseTest(){
  h.removeCallbacks(testTimeout);
  if(counting){w.setKeepScreenOn(wasAwake);counting=false;}
  AudioFocusRequest f=testFocus;testFocus=null;
  if(f==null)return;
  AudioManager a=levels.a;
  try{
   int n=a.getStreamVolume(3);
   if(testStart>=0&&n>testStart){
    a.setStreamVolume(3,testStart,0);
    levels.last=-1;
   }
  }catch(Exception ignored){}
  testStart=-1;
  try{a.abandonAudioFocusRequest(f);}catch(Exception ignored){}
 }
 void interruptTest(){
  if(!counting&&testFocus==null)return;
  testGeneration++;
  if(job!=null){job.cancel=true;job=null;}
  int start=testStart;releaseTest();
  if(ready&&start>=0){
   int lim=Math.max(1,levels.a.getStreamMaxVolume(3));
   int v=Math.min(start,levels.a.getStreamVolume(3));
   enqueue(new byte[]{4,3,(byte)Math.round(63f*v/lim)});
  }
  js("stopAll('Test durduruldu.',false,true)");
 }
 public class Link {
  @JavascriptInterface public void countdown(){h.post(()->{
   if(!active||!ready||counting)return;
   counting=true;wasAwake=w.getKeepScreenOn();w.setKeepScreenOn(true);
   h.postDelayed(testTimeout,210000);
  });}
  @JavascriptInterface public boolean armTest(){
   if(!counting||testFocus!=null||!active||!ready||checkAudio()!=0)return false;
   try{
    AudioManager a=levels.a;
    AudioFocusRequest f=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
     .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
     .setOnAudioFocusChangeListener(n->{if(n<0)interruptTest();},h).build();
    testStart=Math.min(a.getStreamVolume(3),(int)(a.getStreamMaxVolume(3)*.8));
    if(a.requestAudioFocus(f)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){testStart=-1;return false;}
    testFocus=f;
    if(!active||!ready){h.post(()->interruptTest());return false;}
    return true;
   }catch(Exception e){testStart=-1;return false;}
  }
  @JavascriptInterface public boolean testReady(){return active&&ready&&testFocus!=null;}
  @JavascriptInterface public void endTest(){h.post(()->releaseTest());}

  @JavascriptInterface public int checkAudio(){
   try{
    if(checkSelfPermission("android.permission.RECORD_AUDIO")!=0)return -1;
    AudioManager a=getSystemService(AudioManager.class);
    if(a.isVolumeFixed()||a.getMode()!=AudioManager.MODE_NORMAL||!a.isBluetoothA2dpOn())return -2;
    int count=0;
    for(android.media.AudioDeviceInfo x:a.getDevices(AudioManager.GET_DEVICES_OUTPUTS))
     if(x.getType()==android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)count++;
    if(count!=1)return -2;
    return a.isMusicActive()?1:0;
   }catch(Exception e){return -2;}
  }
  @JavascriptInterface public void transport(boolean play){h.post(()->{
   int s=checkAudio();
   if(!active||!ready||s<0||(s==1)==play)return;
   try{AudioManager a=getSystemService(AudioManager.class);
    for(int i=0;i<2;i++)a.dispatchMediaKeyEvent(new KeyEvent(i,play?126:127));
   }catch(Exception ignored){}
  });}

  @JavascriptInterface public String curve(){return getSharedPreferences("audio",0).getString("curve","");}
  @JavascriptInterface public void profile(String data){if(data.length()<1024)getSharedPreferences("audio",0).edit().putString("curve",data).apply();}
  @JavascriptInterface public String dynamic(){return getSharedPreferences("audio",0).getString("dynamic","");}
  @JavascriptInterface public void remember(String data){if(data.isEmpty()||data.matches("[0-9a-e]{2}"))getSharedPreferences("audio",0).edit().putString("dynamic",data).apply();}
  @JavascriptInterface public void begin(){h.post(()->measure(false));}
  @JavascriptInterface public void scanVolume(){h.post(()->measure(true));}
  @JavascriptInterface public void cancel(){h.post(()->stopCabin());}
  @JavascriptInterface public void toggleFullscreen(){h.post(()->{
   if(isDestroyed()||isFinishing())return;
   fullscreen=!fullscreen;
   getSharedPreferences("display",0).edit().putBoolean("fullscreen",fullscreen).apply();
   applyBars();js("showFull("+fullscreen+")");
  });}
  @JavascriptInterface public void orientation(int mode){h.post(()->setRequestedOrientation(mode==1?6:mode==2?1:13));}
  @JavascriptInterface public String sequence(){return getSharedPreferences("led",0).getString("seq","0123456:3");}
  @JavascriptInterface public void save(String value){if(value.matches("[0-6]{0,16}:([1-9]|10)"))getSharedPreferences("led",0).edit().putString("seq",value).apply();}
  @JavascriptInterface public void connect(boolean on){h.post(()->{
   wanted=on;close();retries=0;asked=false;if(on)start();else state("Bağlantı kapalı");});}
  @JavascriptInterface public void send(String hex){
   if(!hex.matches("01(01|03|020[12])|030[12]00|040[124]|0403[0-3][0-9a-f]|080[2-6]|0901|0a0[1-4]0[0-9a-e]|0b0[0-6]|0e000[1-8]"))return;
   byte[] p=new byte[hex.length()/2];for(int i=0;i<p.length;i++)p[i]=(byte)Integer.parseInt(hex.substring(i*2,i*2+2),16);
   long generation=testGeneration;h.post(()->{if(generation!=testGeneration)return;if(ready&&(active||syncing&&(hex.startsWith("0403")||hex.equals("0103"))))enqueue(p);else if(active)toast("Önce teybe bağlan");});
  }
  @JavascriptInterface public void media(int key){if(key!=85&&key!=87&&key!=88)return;h.post(()->{
    if(!active)return;
    AudioManager a=getSystemService(AudioManager.class);for(int i=0;i<2;i++)a.dispatchMediaKeyEvent(new KeyEvent(i,key));
    h.postDelayed(()->{if(loaded)js("playing("+a.isMusicActive()+")");},450);
  });}
 }
}
