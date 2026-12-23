package tr.ma.performans131;
import android.app.*;
import android.content.Intent;
import android.os.IBinder;
import android.media.AudioManager;
import android.view.KeyEvent;

public final class VolumeService extends Service {
 public IBinder onBind(Intent i){return null;}
 public int onStartCommand(Intent i,int flags,int id){
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("sync","Teyp sesi",NotificationManager.IMPORTANCE_LOW));
  PendingIntent open=PendingIntent.getActivity(this,132,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
  startForeground(132,new Notification.Builder(this,"sync").setSmallIcon(android.R.drawable.ic_media_play)
   .setContentTitle("Fİ AUDIO · Ses eşleme").setContentText("Telefon ve teyp bağlı").setOngoing(true)
   .setContentIntent(open).setShowWhen(false).build());
  Main m=Connect.owner.get();
  if(m==null||!m.ready||m.demo)stopSelf(id);
  return START_NOT_STICKY;
 }
 static boolean adjust(AudioManager a,KeyEvent e){
  int k=e.getKeyCode();
  if(k!=KeyEvent.KEYCODE_VOLUME_UP&&k!=KeyEvent.KEYCODE_VOLUME_DOWN)return false;
  if(a==null||a.isVolumeFixed()||a.getMode()!=AudioManager.MODE_NORMAL)return false;
  if(e.getAction()==KeyEvent.ACTION_UP)return true;
  if(e.getAction()!=KeyEvent.ACTION_DOWN)return false;
  try{
   int stream=AudioManager.STREAM_MUSIC;
   Main owner=Connect.owner.get();
   int dir=k==KeyEvent.KEYCODE_VOLUME_UP?1:-1;
   if(owner!=null&&owner.ready&&!owner.demo&&owner.job==null&&owner.levels!=null&&a.isBluetoothA2dpOn()){
    int n=LevelKey.next(a.getStreamVolume(stream),a.getStreamMaxVolume(stream),dir,owner.levels.keys);
    a.setStreamVolume(stream,n,0);
   }else a.adjustStreamVolume(stream,dir,0);
   return true;
  }
  catch(Exception ex){return false;}
 }
}
