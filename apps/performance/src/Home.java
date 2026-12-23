package tr.ma.performans131;
import android.widget.Toast;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.*;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.view.*;
import android.webkit.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.media.session.*;
import android.net.Uri;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
import org.json.*;
public final class Home extends Activity {
 final ReceiverPanel rx=new ReceiverPanel(this);
 final Obd obd=new Obd(this);
 final Handler h=new Handler(Looper.getMainLooper());
 final ExecutorService work=Executors.newSingleThreadExecutor();
 final Map<String,ComponentName> choices=new ConcurrentHashMap<>();
 final Map<String,PendingIntent> notes=new ConcurrentHashMap<>();
 SharedPreferences prefs;WebView web;AudioManager audio;boolean visible,loaded,busy,lite;
 final int music=AudioManager.STREAM_MUSIC;
 void js(String code){if(visible&&loaded)web.evaluateJavascript(code,null);}
 void tell(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void launch(Intent i){try{startActivity(i);}catch(Exception e){tell("Bu işlem için uygulama bulunamadı");}}
 void bars(){
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
 }
 void settings(){
  WindowManager.LayoutParams p=getWindow().getAttributes();p.screenBrightness=prefs.getInt("light",-1)<0?-1:prefs.getInt("light",60)/100f;
  getWindow().setAttributes(p);web.setKeepScreenOn(prefs.getBoolean("wake",false));
 }
 public void onCreate(Bundle state){
  super.onCreate(state);prefs=getSharedPreferences("launcher",0);
  ActivityManager.MemoryInfo mem=new ActivityManager.MemoryInfo();getSystemService(ActivityManager.class).getMemoryInfo(mem);
  lite=prefs.getBoolean("lite",mem.totalMem<1800L*1024*1024);
  audio=getSystemService(AudioManager.class);setVolumeControlStream(music);
  web=new WebView(this);web.setBackgroundColor(0xff0b1016);setContentView(web);
  WebSettings s=web.getSettings();s.setJavaScriptEnabled(true);s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setBlockNetworkLoads(true);
  web.addJavascriptInterface(rx,"Receiver");web.addJavascriptInterface(obd,"Obd");web.addJavascriptInterface(new Bridge(),"Desk");
  web.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
   public void onPageFinished(WebView v,String u){loaded=true;if(visible)refresh();}
  });
  web.loadUrl("file:///android_asset/home.html");settings();
 }
 public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus)bars();}
 public void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(loaded)web.evaluateJavascript("front()",null);}
 public void onBackPressed(){web.evaluateJavascript("goBack()",v->{if("false".equals(v)&&!isHome())finish();});}
 boolean isHome(){
  ResolveInfo a=getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),PackageManager.MATCH_DEFAULT_ONLY);
  return a!=null&&a.activityInfo!=null&&getPackageName().equals(a.activityInfo.packageName);
 }
 void refresh(){h.removeCallbacks(loop);loop.run();js("updateDefault("+isHome()+")");}
 public boolean dispatchKeyEvent(KeyEvent e){
  if(!VolumeService.adjust(audio,e))return super.dispatchKeyEvent(e);
  showSound();return true;
 }
 void showSound(){js("sound("+audio.getStreamVolume(music)+","+audio.getStreamMaxVolume(music)+","+audio.isMusicActive()+")");}
 protected void onResume(){super.onResume();visible=true;web.onResume();rx.continuePairing();bars();if(loaded){refresh();js("if(screen==='letters')Desk.notifications();if(screen==='receiver')rxResume()");}}
 protected void onPause(){visible=false;rx.stop();obd.stop();web.evaluateJavascript("obdStopped()",null);h.removeCallbacks(loop);web.onPause();super.onPause();}
 protected void onDestroy(){loaded=false;rx.destroy();work.shutdownNow();h.removeCallbacksAndMessages(null);web.destroy();super.onDestroy();}
 public void onRequestPermissionsResult(int r,String[] p,int[] g){
  super.onRequestPermissionsResult(r,p,g);
  if(r==73)rx.permission(g.length==2&&g[0]==0&&g[1]==0);
  if(r==72)h.postDelayed(()->{if(visible)js("if(screen==='receiver')rxResume()");},350);
  if(r==71)h.postDelayed(()->{if(g.length>0&&g[0]==0)obd.devices();else js("obdStatus('Yakındaki cihazlar izni gerekiyor')");},350);
 }
 protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==74&&result>0)rx.visibleUntil=SystemClock.elapsedRealtime()+result*1000L;
  if(request==74)tell(result>0?"Tablet "+result+" saniye görünür":"Görünürlük başlatılmadı");
  if(request==40&&result==RESULT_OK&&data!=null&&data.getData()!=null){
   Uri u=data.getData();if(!"content".equals(u.getScheme()))return;
   String type=getContentResolver().getType(u);
   if(type!=null&&(type.startsWith("audio/")||type.startsWith("video/")))launch(new Intent(Intent.ACTION_VIEW).setDataAndType(u,type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
   else tell("Ses veya video dosyası seç");
  }
 }
 String picture(Drawable d,int side){
  if(d==null)return "";
  try{
   Bitmap b=Bitmap.createBitmap(side,side,Bitmap.Config.ARGB_8888);
   d.setBounds(0,0,side,side);d.draw(new Canvas(b));
   ByteArrayOutputStream buf=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.PNG,100,buf);b.recycle();
   return "data:image/png;base64,"+android.util.Base64.encodeToString(buf.toByteArray(),2);
  }catch(Exception e){return "";}
 }
 void apps(){
  work.execute(()->{
   PackageManager pm=getPackageManager();JSONArray list=new JSONArray();
   List<ResolveInfo> rows=pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0);
   Map<String,ComponentName> current=new HashMap<>();
   for(ResolveInfo row:rows)try{
    ActivityInfo a=row.activityInfo;if(!a.exported||!a.enabled||a.packageName.equals(getPackageName()))continue;
    ComponentName c=new ComponentName(a.packageName,a.name);String id=c.flattenToString();
    if(current.put(id,c)!=null)continue;
    list.put(new JSONArray().put(id).put(row.loadLabel(pm).toString()));
   }catch(Exception ignored){}
   choices.clear();choices.putAll(current);h.post(()->js("listApps("+list+")"));
  });
 }
 volatile String mediaKey="";
 void readMusic(){
  String title="",artist="",cover="",name="",key="";
  boolean allowed=false;int best=-1;MediaController player=null;
  try{
   ComponentName cn=new ComponentName(this,Now.class);
   allowed=getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(cn);
   if(allowed)for(MediaController c:getSystemService(MediaSessionManager.class).getActiveSessions(cn)){
    PlaybackState st=c.getPlaybackState();int score=st==null?0:st.getState()==3?10:st.getState()==2?5:1;
    if(c.getMetadata()!=null&&score>best){best=score;player=c;}
   }
   if(player!=null){
    MediaMetadata md=player.getMetadata();MediaDescription desc=md.getDescription();
    title=Tracks.text(desc.getTitle());artist=Tracks.text(desc.getSubtitle());
    String pkg=player.getPackageName();name=pkg;
    try{PackageManager pm=getPackageManager();name=pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();}catch(Exception ignored){}
    Bitmap b=md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
    if(b==null)b=md.getBitmap(MediaMetadata.METADATA_KEY_ART);
    if(b==null)b=desc.getIconBitmap();
    key=JSONObject.quote(pkg)+JSONObject.quote(title)+JSONObject.quote(artist);
    if(b!=null&&!mediaKey.equals(key)){
     if(b.getConfig()==Bitmap.Config.HARDWARE)b=b.copy(Bitmap.Config.ARGB_8888,false);
     cover=picture(new BitmapDrawable(getResources(),b),lite?72:144);
     if(!cover.isEmpty())mediaKey=key;
    }else if(b==null&&!mediaKey.equals(key)&&Now.current!=null){
     for(StatusBarNotification item:Now.current.getActiveNotifications()){
      Notification note=item.getNotification();
      if(!pkg.equals(item.getPackageName())||!player.getSessionToken().equals(note.extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)))continue;
      String label=Tracks.text(note.extras.getCharSequence(Notification.EXTRA_TITLE));
      if(!label.isEmpty()&&!title.equalsIgnoreCase(label))continue;
      Icon art=note.getLargeIcon();
      if(art!=null&&(Build.VERSION.SDK_INT<28||Modern.V28.bitmap(art))){
       cover=picture(art.loadDrawable(this),lite?72:144);
       if(!cover.isEmpty()){mediaKey=key;break;}
      }
     }
    }
   }
  }catch(Exception ignored){}
  if(!mediaKey.equals(key))mediaKey="";
  String out="track("+JSONObject.quote(title)+","+JSONObject.quote(artist)+","+JSONObject.quote(name)+","+JSONObject.quote(cover)+","+allowed+")";
  h.post(()->{busy=false;if(!visible)mediaKey="";js(out);});
 }
 final Runnable loop=new Runnable(){public void run(){
  if(!visible||!loaded)return;
  js("sound("+audio.getStreamVolume(music)+","+audio.getStreamMaxVolume(music)+","+audio.isMusicActive()+")");
  if(!busy){busy=true;work.execute(()->readMusic());}
  h.postDelayed(this,lite?1650:800);
 }};
 final Map<String,Long> clearable=new HashMap<>();
 final Runnable reloadNotes=this::renderNotes;
 boolean canDismiss(StatusBarNotification sb){
  Notification a=sb.getNotification();
  return (a.flags&Notification.FLAG_GROUP_SUMMARY)==0&&!Notification.CATEGORY_SERVICE.equals(a.category)
   &&!a.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)&&a.visibility!=Notification.VISIBILITY_SECRET&&sb.isClearable()&&!sb.isOngoing()&&(a.flags&Notification.FLAG_FOREGROUND_SERVICE)==0;
 }
 void renderNotes(){
  if(!visible||!loaded)return;
  Now n=Now.current;JSONArray arr=new JSONArray();notes.clear();clearable.clear();
  if(n!=null)try{
   android.service.notification.NotificationListenerService.RankingMap map=n.getCurrentRanking();
   android.service.notification.NotificationListenerService.Ranking rank=new android.service.notification.NotificationListenerService.Ranking();
   for(StatusBarNotification sb:n.getActiveNotifications()){
    Notification a=sb.getNotification();if(!canDismiss(sb))continue;
    if(map!=null&&map.getRanking(sb.getKey(),rank)&&(rank.getImportance()<=NotificationManager.IMPORTANCE_MIN||
      (Build.VERSION.SDK_INT>=28&&(rank.isSuspended()||(rank.getSuppressedVisualEffects()&NotificationManager.Policy.SUPPRESSED_EFFECT_NOTIFICATION_LIST)!=0))))continue;
    String title=Tracks.text(a.extras.getCharSequence(Notification.EXTRA_TITLE));
    String body=Tracks.text(a.extras.getCharSequence(Notification.EXTRA_BIG_TEXT),a.extras.getCharSequence(Notification.EXTRA_TEXT));
    if(title.trim().isEmpty()&&body.trim().isEmpty())continue;
    if(a.contentIntent!=null)notes.put(sb.getKey(),a.contentIntent);
    boolean can=canDismiss(sb);
    if(can)clearable.put(sb.getKey(),sb.getPostTime());
    arr.put(new JSONArray().put(sb.getKey()).put(title.isEmpty()?sb.getPackageName():title).put(body).put(can));
   }
  }catch(Exception ignored){n=null;arr=new JSONArray();clearable.clear();}
  js("inbox("+arr+","+(n!=null)+")");
 }
 public class Bridge {
  @JavascriptInterface public String activeScale(){
   Main m=Connect.owner.get();
   return m==null||m.levels==null?"":m.levels.activeScale;
  }
  @JavascriptInterface public void albumTheme(boolean on){prefs.edit().putBoolean("albumTheme",on).apply();}
  @JavascriptInterface public String profile(){
   return new JSONArray().put(lite).put(prefs.getBoolean("wake",false)).put(prefs.getInt("light",-1)).put(prefs.getString("pins","{}")).put(prefs.getString("name","Focus MK1")).put(prefs.getBoolean("albumTheme",true)).toString();
  }
  @JavascriptInterface public void save(String pins,String name){
   if(pins.length()<20000&&name.length()<=26)prefs.edit().putString("pins",pins).putString("name",name).apply();
  }
  @JavascriptInterface public void display(boolean low,boolean wake,int light){
   h.post(()->{lite=low;prefs.edit().putBoolean("lite",low).putBoolean("wake",wake).putInt("light",light<0?-1:Math.min(100,Math.max(6,light))).apply();settings();});
  }
  @JavascriptInterface public void load(){apps();}
  @JavascriptInterface public void icons(String req){
   work.execute(()->{
    try{JSONArray ids=new JSONArray(req),result=new JSONArray();
     for(int j=0;j<Math.min(18,ids.length());j++){
      String id=ids.getString(j);ComponentName c=choices.get(id);if(c==null)continue;
      try{result.put(new JSONArray().put(id).put(picture(getPackageManager().getActivityIcon(c),lite?42:72)));}catch(Exception ignored){}
     }
     h.post(()->js("icons("+result+")"));
    }catch(Exception ignored){}
   });
  }
  @JavascriptInterface public void open(String id){h.post(()->{
   ComponentName c=choices.get(id);if(c==null){tell("Uygulama bulunamadı. Kısayolu düzenle.");apps();return;}
   launch(Intent.makeMainActivity(c).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
  });}
  @JavascriptInterface public void volume(int n){h.post(()->{try{audio.setStreamVolume(music,Math.max(0,Math.min(n,audio.getStreamMaxVolume(music))),0);showSound();}catch(Exception e){tell("Ses değiştirilemedi");}});}
  @JavascriptInterface public void media(int key){if(key==85||key==87||key==88)h.post(()->{
   for(int i=0;i<2;i++)audio.dispatchMediaKeyEvent(new KeyEvent(i,key));
  });}
  @JavascriptInterface public void notifications(){h.post(()->renderNotes());}
  @JavascriptInterface public void dismissNotes(String json){h.post(()->{
   if(!visible||!loaded||json.length()>100000)return;
   Now n=Now.current;
   if(n==null){renderNotes();return;}
   try{
    JSONArray ids=new JSONArray(json);
    Set<String> requested=new HashSet<>();
    for(int i=0;i<ids.length();i++)requested.add(ids.getString(i));
    ArrayList<String> keys=new ArrayList<>();
    for(StatusBarNotification sb:n.getActiveNotifications()){
     Long stamp=clearable.get(sb.getKey());
     if(requested.contains(sb.getKey())&&stamp!=null&&stamp.longValue()==sb.getPostTime()&&canDismiss(sb))keys.add(sb.getKey());
    }
    if(!keys.isEmpty())n.cancelNotifications(keys.toArray(new String[0]));
   }catch(Exception e){tell("Bildirim temizlenemedi");}
   h.removeCallbacks(reloadNotes);h.postDelayed(reloadNotes,650);
  });}
  @JavascriptInterface public void note(String id){h.post(()->{try{PendingIntent action=notes.get(id);if(action!=null)action.send();}catch(Exception e){tell("Bildirim artık etkin değil");}});}
  @JavascriptInterface public void action(String id){h.post(()->{
   switch(id){
    case "remote":launch(new Intent(Home.this,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));break;
    case "wifi":launch(new Intent(Settings.ACTION_WIFI_SETTINGS));break;
    case "bt":launch(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));break;
    case "gps":launch(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));break;
    case "settings":launch(new Intent(Settings.ACTION_SETTINGS));break;
    case "home":launch(new Intent(Settings.ACTION_HOME_SETTINGS));break;
    case "access":launch(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));break;
    case "dial":launch(new Intent(Intent.ACTION_DIAL));break;
    case "maps":launch(new Intent(Intent.ACTION_VIEW,Uri.parse("geo:0,0?q=")));break;
    case "files":
     try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","video/*"}),40);}catch(Exception e){tell("Dosya seçici bulunamadı");}break;
    case "exit":if(!isHome())finish();else launch(new Intent(Settings.ACTION_HOME_SETTINGS));break;
   }
  });}
 }
}
