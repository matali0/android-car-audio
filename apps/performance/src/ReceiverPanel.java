package tr.ma.performans131;
import android.bluetooth.*;
import android.media.browse.MediaBrowser;
import android.content.ComponentName;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.session.*;
import android.os.Build;
import android.webkit.JavascriptInterface;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

// AOSP vehicle roles. OEM firmware can omit them or restrict individual commands.
final class ReceiverPanel implements BluetoothProfile.ServiceListener {
 static final int MUSIC=11, REMOTE=12, PHONE=16;
 final Home ui;
 final BluetoothAdapter bt=BluetoothAdapter.getDefaultAdapter();
 final Map<Integer,BluetoothProfile> profiles=new ConcurrentHashMap<>();
 final Set<Integer> requested=new HashSet<>();
 final ExecutorService io=Executors.newSingleThreadExecutor();
 boolean active,busy;
 volatile int generation;
 volatile String selected="";
 ReceiverPanel(Home h){ui=h;}
 // Use only Bluetooth sessions. Global media keys can also control local players.
 static final String PACKAGE="com.android.bluetooth";
 MediaBrowser browser;
 volatile MediaController bluetoothPlayer;
 void disconnectBrowser(){
  MediaBrowser old=browser;browser=null;bluetoothPlayer=null;
  if(old!=null)try{old.disconnect();}catch(Exception ignored){}
 }
 void connectBrowser(){
  final int epoch=generation;
  try{
   browser=new MediaBrowser(ui,new ComponentName(PACKAGE,PACKAGE+".avrcpcontroller.BluetoothMediaBrowserService"),
    new MediaBrowser.ConnectionCallback(){
     public void onConnected(){
      if(!active||generation!=epoch||browser==null)return;
      try{bluetoothPlayer=new MediaController(ui,browser.getSessionToken());poll();}catch(Exception ignored){}
     }
     public void onConnectionSuspended(){if(epoch==generation)bluetoothPlayer=null;}
     public void onConnectionFailed(){if(epoch==generation)bluetoothPlayer=null;}
    },null);
   browser.connect();
  }catch(Exception ignored){disconnectBrowser();}
 }
 MediaController session(){
  try{
   for(MediaController c:ui.getSystemService(MediaSessionManager.class).getActiveSessions(new ComponentName(ui,Now.class))){
    if(PACKAGE.equals(c.getPackageName()))return c;
   }
  }catch(Exception ignored){}
  return bluetoothPlayer;
 }
 boolean transport(int k){
  MediaController c=session();
  if(c==null)return false;
  try{
   MediaController.TransportControls controls=c.getTransportControls();
   switch(k){
    case 68:controls.play();break;
    case 70:controls.pause();break;
    case 75:controls.skipToNext();break;
    case 76:controls.skipToPrevious();break;
    default:return false;
   }
   return true;
  }catch(Exception ignored){return false;}
 }
 String playing(){
  MediaController c=session();
  if(c==null)return "";
  try{
   PlaybackState st=c.getPlaybackState();
   String line=st==null?"":st.getState()==3?"Çalıyor":st.getState()==2?"Duraklatıldı":"";
   MediaMetadata md=c.getMetadata();
   if(md!=null){
    MediaDescription desc=md.getDescription();
    for(CharSequence item:new CharSequence[]{desc.getTitle(),desc.getSubtitle()})
     if(item!=null&&item.length()>0)line+=(line.isEmpty()?"":" · ")+item;
   }
   return line.length()>180?line.substring(0,180):line;
  }catch(Exception ignored){return "";}
 }
 boolean allowed(){return Build.VERSION.SDK_INT<31||ui.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")==0;}
 public void onServiceConnected(int id,BluetoothProfile p){
  if(!active||!requested.contains(id)){release(id,p);return;}
  profiles.put(id,p);poll();
 }
 public void onServiceDisconnected(int id){profiles.remove(id);}
 void release(int id,BluetoothProfile p){try{bt.closeProfileProxy(id,p);}catch(Exception ignored){}}
 void stop(){
  generation++;active=false;disconnectBrowser();ui.h.removeCallbacks(tick);
  for(Map.Entry<Integer,BluetoothProfile> e:profiles.entrySet())release(e.getKey(),e.getValue());
  profiles.clear();requested.clear();
 }
 void destroy(){stop();io.shutdownNow();}
 @JavascriptInterface public void close(){ui.h.post(this::stop);}
 @JavascriptInterface public void resume(){ui.h.post(()->start(false));}
 @JavascriptInterface public void open(){ui.h.post(()->start(true));}
 volatile long visibleUntil;
 boolean pending;
 void permission(boolean ok){
  if(!ok){pending=false;ui.tell("Görünürlük için Yakındaki cihazlar izni gerekli");return;}
  pending=true;ui.h.post(this::continuePairing);
 }
 void continuePairing(){
  if(!ui.visible||!pending)return;
  pending=false;
  try{
   android.content.Intent intent=new android.content.Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE);
   intent.putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION,120);
   ui.startActivityForResult(intent,74);
  }catch(Exception e){ui.tell("Android görünürlük isteğini açamadı");}
 }
 @JavascriptInterface public void discover(){ui.h.post(()->{
  if(!ui.visible||bt==null){ui.tell("Bluetooth adaptörü bulunamadı");return;}
  if(Build.VERSION.SDK_INT>=31&&(!allowed()||ui.checkSelfPermission("android.permission.BLUETOOTH_ADVERTISE")!=0)){
   ui.requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT","android.permission.BLUETOOTH_ADVERTISE"},73);return;
  }
  permission(true);
 });}
 void start(boolean prompt){
  if(!ui.visible)return;
  stop();
  if(bt==null){message("Android Bluetooth adaptörü bulunamadı");return;}
  if(!allowed()){
   message("Yakındaki cihazlar izni gerekiyor");
   if(prompt)ui.requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},72);
   return;
  }
  try{
   if(!bt.isEnabled()){message("Bluetooth kapalı. Görünür ol düğmesine dokun.");return;}
   active=true;connectBrowser();selected=ui.prefs.getString("receiver","");
   for(int id:new int[]{MUSIC,REMOTE,PHONE})try{
    requested.add(id);if(!bt.getProfileProxy(ui,this,id))requested.remove(id);
   }catch(Exception ignored){requested.remove(id);}
   poll();
  }catch(Exception e){message("Bluetooth erişimi kısıtlı");}
 }
 void message(String text){ui.js("rxError("+JSONObject.quote(text)+")");}
 @JavascriptInterface public void choose(String addr){ui.h.post(()->{
  if(active&&BluetoothAdapter.checkBluetoothAddress(addr)){
   selected=addr;ui.prefs.edit().putString("receiver",addr).apply();poll();
  }
 });}
 // AOSP can restrict profile status separately from device-specific call operations.
 int phoneState(BluetoothProfile p,BluetoothDevice d){
  int failure=-3;
  try{return p.getConnectionState(d);}
  catch(SecurityException denied){failure=-2;}
  catch(RuntimeException unavailable){}
  try{
   if(invoke(PHONE,"getCurrentAgFeatures",d) instanceof android.os.Bundle)return 2;
  }catch(Exception unavailable){}
  try{
   List<?> current=calls(d);
   if(current!=null&&!current.isEmpty())return 2;
  }catch(Exception unavailable){}
  // Aggregate status never identifies a specific peer.
  try{
   int all=bt.getProfileConnectionState(PHONE);
   if(all==2)return -4;
   if(all==0)return 0;
  }catch(RuntimeException ignored){}
  return failure;
 }
 final Runnable tick=this::poll;
 void poll(){
  if(!active||busy)return;
  ui.h.removeCallbacks(tick);busy=true;
  final String addr=selected;
  io.execute(()->{
   JSONArray rows=new JSONArray(),states=new JSONArray();
   boolean present=false;String error=null,callLabel="",local="",connected="";int state=-1;boolean discoverable=false;
   Set<String> peers=new HashSet<>();
   try{
    if(!bt.isEnabled())throw new IllegalStateException();
    local=bt.getName();
    try{discoverable=bt.getScanMode()==BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE;}catch(Exception ignored){discoverable=android.os.SystemClock.elapsedRealtime()<visibleUntil;}
    for(int role:new int[]{MUSIC,PHONE})try{
     BluetoothProfile profile=profiles.get(role);
     if(profile!=null)for(BluetoothDevice peer:profile.getConnectedDevices())peers.add(peer.getAddress());
    }catch(Exception ignored){}
    if(peers.size()==1)connected=peers.iterator().next();
    for(BluetoothDevice d:bt.getBondedDevices()){
     String a=d.getAddress(),n=d.getName();if(a.equals(addr))present=true;
     rows.put(new JSONArray().put(a).put((n==null?"Cihaz":n)+" · "+a.substring(12)));
    }
    BluetoothDevice d=addr.isEmpty()?null:bt.getRemoteDevice(addr);
    for(int id:new int[]{MUSIC,REMOTE,PHONE}){
     BluetoothProfile p=profiles.get(id);int s=-1;
     if(p!=null)try{s=d==null?0:id==PHONE?phoneState(p,d):p.getConnectionState(d);}catch(Exception ignored){s=-2;}
     states.put(s);
    }
    if(states.optInt(2)==2)try{
     List<?> calls=calls(d);
     if(calls!=null&&!calls.isEmpty()){
      Object c=calls.get(0);state=(Integer)c.getClass().getMethod("getState").invoke(c);
      Object n=c.getClass().getMethod("getNumber").invoke(c);
      if(n!=null)callLabel=n.toString();
     }
    }catch(Exception e){state=-2;}
   }catch(Exception e){error="Bluetooth durumunu ve izinleri kontrol et";}
   String track=states.optInt(0)==2&&peers.size()==1?playing():"";
   String result="rxUpdate("+rows+","+JSONObject.quote(addr)+","+states+","+state+","+JSONObject.quote(callLabel)+","+JSONObject.quote(local)+","+discoverable+","+JSONObject.quote(track)+")";
   String auto=connected;boolean stale=!addr.isEmpty()&&!present&&error==null;
   String fault=error;
   ui.h.post(()->{
    busy=false;if(!active)return;
    if(fault!=null)message(fault);
    else if(addr.equals(selected)){
     if(stale||(addr.isEmpty()&&!auto.isEmpty())){selected=auto;ui.prefs.edit().putString("receiver",auto).apply();}
     else ui.js(result);
    }
    ui.h.postDelayed(tick,addr.equals(selected)?1600:30);
   });
  });
 }
 Object invoke(int id,String name,BluetoothDevice d,Object...args)throws Exception{
  BluetoothProfile p=profiles.get(id);
  Class<?>[] types=new Class<?>[args.length+1];types[0]=BluetoothDevice.class;
  Object[] all=new Object[types.length];all[0]=d;
  for(int i=0;i<args.length;i++){all[i+1]=args[i];types[i+1]=args[i] instanceof Integer?int.class:args[i].getClass();}
  return p.getClass().getMethod(name,types).invoke(p,all);
 }
 List<?> calls(BluetoothDevice d)throws Exception{return (List<?>)invoke(PHONE,"getCurrentCalls",d);}
 @JavascriptInterface public void command(String addr,String cmd,String arg){ui.h.post(()->{
  if(!active||!ui.visible||!selected.equals(addr)||addr.isEmpty())return;
  final int token=generation;final long sent=android.os.SystemClock.elapsedRealtime();
  io.execute(()->{
   try{
    BluetoothDevice d=bt.getRemoteDevice(addr);
    if(!selected.equals(addr)||d.getBondState()!=BluetoothDevice.BOND_BONDED)return;
    if(token!=generation||android.os.SystemClock.elapsedRealtime()-sent>2000)return;
    int id=cmd.equals("music")?MUSIC:cmd.equals("phone")?PHONE:cmd.equals("key")?REMOTE:PHONE;
    BluetoothProfile p=profiles.get(id);
    if(p==null)throw new IllegalStateException();
    int status=id==PHONE?phoneState(p,d):p.getConnectionState(d);
    if(status<0||token!=generation||!selected.equals(addr))throw new IllegalStateException();
    boolean linked=status==BluetoothProfile.STATE_CONNECTED;
    Object result;
    if(cmd.equals("music")||cmd.equals("phone")){
     if(linked!=arg.equals("disconnect"))return;
     result=invoke(id,linked?"disconnect":"connect",d);
    }else{
     if(!linked)return;
     switch(cmd){
      case "key":
       int k=Integer.parseInt(arg);if(k!=68&&k!=70&&k!=75&&k!=76)return;
       List<BluetoothDevice> remotes=p.getConnectedDevices();
       if(remotes.size()!=1||!remotes.contains(d)){
        ui.h.post(()->{if(token==generation)ui.tell("Tek bir Bluetooth medya cihazı bağla.");});return;
       }
       if(!transport(k)){
        invoke(REMOTE,"sendPassThroughCmd",d,k,0);
        invoke(REMOTE,"sendPassThroughCmd",d,k,1);
       }
       ui.h.postDelayed(()->{if(token==generation)poll();},450);return;
      case "dial":
       if(!arg.matches("[+]?[0-9]{5,15}"))return;
       result=invoke(PHONE,"dial",d,arg);break;
      case "answer":result=invoke(PHONE,"acceptCall",d,0);break;
      case "reject":result=invoke(PHONE,"rejectCall",d);break;
      case "end":
       List<?> list=calls(d);if(list==null||list.isEmpty())return;
       result=invoke(PHONE,"terminateCall",d,list.get(0));break;
      default:return;
     }
    }
    if(result==null||Boolean.FALSE.equals(result))throw new IllegalStateException();
    ui.h.post(()->{if(active)poll();});
   }catch(Exception e){ui.h.post(()->{if(active&&token==generation){
    if(cmd.equals("key"))ui.js("rxControlError()");
    else if(!cmd.equals("music")){
     Throwable cause=e instanceof java.lang.reflect.InvocationTargetException?e.getCause():e;
     ui.tell(cause instanceof SecurityException?"Android bu HFP komutuna izin vermedi.":cause instanceof NoSuchMethodException?"Android bu HFP komutunu uygulamaya sunmuyor.":"Telefon HFP komutunu tamamlayamadı.");
    }else ui.tell("Bluetooth işlemi gerçekleştirilemedi.");
   };});}
  });
 });}
}
