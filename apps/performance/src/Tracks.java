package tr.ma.performans131;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.media.session.*;
import android.os.*;
import android.service.notification.StatusBarNotification;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;
import org.json.JSONObject;

final class Tracks {
 final Main m;
 final ComponentName listener;
 final ExecutorService worker=Executors.newSingleThreadExecutor();
 int generation;
 boolean busy;
 String last="",identity="";
 MediaController current;long length;int serial;
 Tracks(Main main){m=main;listener=new ComponentName(m,Now.class);}
 void start(){m.h.removeCallbacks(tick);last="";tick.run();}
 void pause(){generation++;m.h.removeCallbacks(tick);}
 void destroy(){pause();worker.shutdownNow();}
 final Runnable tick=new Runnable(){public void run(){
  if(!m.loaded||!m.active||worker.isShutdown())return;
  if(!busy){
   busy=true;final int id=generation;
   worker.execute(()->{
    Song result=new Song();
    try{result=read();}catch(Exception ignored){}
    final Song s=result;
    m.h.post(()->{
     busy=false;
     if(!m.loaded||!m.active||id!=generation)return;
     current=s.player;length=s.duration;
     String name=s.source+"|"+s.title+"|"+s.artist;
     if(!identity.equals(name)){identity=name;serial++;}
     m.js("timeline("+serial+","+s.position+","+length+","+s.rate+","+s.seek+")");
     String key=s.source+"|"+s.title+"|"+s.artist+"|"+s.live+"|"+s.granted+"|"+s.cover.hashCode();
     if(!key.equals(last)){
      last=key;
      m.js("nowPlaying("+JSONObject.quote(s.title)+","+JSONObject.quote(s.artist)+","+JSONObject.quote(s.cover)+","+JSONObject.quote(s.source)+","+s.live+","+s.granted+")");
     }
    });
   });
  }
  m.h.postDelayed(this,1100);
 }};
 static final class Song {MediaController player;long duration,position;float rate;boolean seek;String title="",artist="",cover="",source="";boolean live,granted;}
 static String text(CharSequence... values){
  for(CharSequence v:values)if(v!=null&&!v.toString().trim().isEmpty()){
   String s=v.toString().trim();return s.substring(0,Math.min(s.length(),350));
  }
  return "";
 }
 String label(String pkg){
  switch(pkg){
   case "com.google.android.apps.youtube.music":return "YouTube Music";
   case "com.spotify.music":return "Spotify";
   case "com.google.android.youtube":return "YouTube";
   case "com.apple.android.music":return "Apple Music";
   case "com.deezer.android":return "Deezer";
   case "com.soundcloud.android":return "SoundCloud";
   case "com.amazon.mp3":return "Amazon Music";
   default:try{PackageManager pm=m.getPackageManager();return pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString();}catch(Exception e){return pkg;}
  }
 }
 String asCover(Drawable d){
  if(d==null)return "";
  try{
   Bitmap b=Bitmap.createBitmap(300,300,Bitmap.Config.ARGB_8888);
   Canvas c=new Canvas(b);
   int w=Math.max(1,d.getIntrinsicWidth()),h=Math.max(1,d.getIntrinsicHeight());
   float scale=300f/Math.min(w,h);
   int l=Math.round((300-w*scale)/2),t=Math.round((300-h*scale)/2);
   d.setBounds(l,t,300-l,300-t);d.draw(c);
   ByteArrayOutputStream o=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.JPEG,88,o);b.recycle();
   return "data:image/jpeg;base64,"+android.util.Base64.encodeToString(o.toByteArray(),2);
  }catch(Exception e){return "";}
 }
 Song read(){
  Song s=new Song();
  Now service=Now.current;
  s.granted=m.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(listener);
  if(!s.granted)return s;
  MediaController selected=null;
  int best=-1;
  try{
   for(MediaController c:m.getSystemService(MediaSessionManager.class).getActiveSessions(listener)){
    try{
     PlaybackState state=c.getPlaybackState();
     int code=state==null?0:state.getState();
     int score=code==PlaybackState.STATE_PLAYING?100:code==PlaybackState.STATE_BUFFERING?75:code==PlaybackState.STATE_PAUSED?45:5;
     if(c.getMetadata()!=null)score+=9;
     if(score>best){best=score;selected=c;}
    }catch(Exception ignored){}
   }
  }catch(Exception ignored){}
  String pkg=selected==null?"":selected.getPackageName();
  Notification note=null;
  if(service!=null)try{
   for(StatusBarNotification item:service.getActiveNotifications()){
    Notification n=item.getNotification();
    if(!n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION))continue;
    if(!pkg.isEmpty()&&!pkg.equals(item.getPackageName()))continue;
    if(selected!=null&&!selected.getSessionToken().equals(n.extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)))continue;
    pkg=item.getPackageName();note=n;break;
   }
  }catch(Exception ignored){}
  if(pkg.isEmpty())return s;
  s.source=label(pkg);
  s.live=best>=100||selected==null&&m.getSystemService(AudioManager.class).isMusicActive();
  if(selected!=null)try{
   s.player=selected;
   PlaybackState st=selected.getPlaybackState();
   if(st!=null){
    s.seek=(st.getActions()&PlaybackState.ACTION_SEEK_TO)!=0;
    s.rate=s.live?st.getPlaybackSpeed():0;
    s.position=Math.max(0,st.getPosition());
    if(st.getLastPositionUpdateTime()>0)s.position+=Math.max(0,SystemClock.elapsedRealtime()-st.getLastPositionUpdateTime())*s.rate;
   }
   MediaMetadata md=selected.getMetadata();
   if(md!=null)s.duration=md.getLong(MediaMetadata.METADATA_KEY_DURATION);
   if(md!=null){
    MediaDescription desc=md.getDescription();
    s.title=text(md.getText(MediaMetadata.METADATA_KEY_TITLE),desc.getTitle());
    s.artist=text(md.getText(MediaMetadata.METADATA_KEY_ARTIST),md.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST),desc.getSubtitle());
    Bitmap art=md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
    if(art==null)art=md.getBitmap(MediaMetadata.METADATA_KEY_ART);
    if(art==null)art=desc.getIconBitmap();
    if(art!=null){
     if(art.getConfig()==Bitmap.Config.HARDWARE)art=art.copy(Bitmap.Config.ARGB_8888,false);
     s.cover=asCover(new BitmapDrawable(m.getResources(),art));
    }
   }
  }catch(Exception ignored){}
  if(note!=null){
   String name=text(note.extras.getCharSequence(Notification.EXTRA_TITLE));
   if(s.title.isEmpty()||name.isEmpty()||s.title.equalsIgnoreCase(name)){
    s.title=text(s.title,name);
    s.artist=text(s.artist,note.extras.getCharSequence(Notification.EXTRA_TEXT));
    if(s.cover.isEmpty()&&note.getLargeIcon()!=null){
     Icon i=note.getLargeIcon();
     if(Build.VERSION.SDK_INT<28||Modern.V28.bitmap(i))s.cover=asCover(i.loadDrawable(m));
    }
   }
  }
  return s;
 }
}
