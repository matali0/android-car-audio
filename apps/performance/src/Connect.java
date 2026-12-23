package tr.ma.performans131;
import android.bluetooth.*;
import android.content.*;
import android.app.*;
import android.provider.Settings;
import java.lang.ref.WeakReference;
public class Connect extends BroadcastReceiver{
 static WeakReference<Main> owner=new WeakReference<>(null);
 static final int ID=131;
 public void onReceive(Context c,Intent i){
  try{
   if(c.getSharedPreferences("display",0).getBoolean("demo",false))return;
   BluetoothDevice d=i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
   SharedPreferences p=c.getSharedPreferences("car",0);
   if(d==null||!d.getAddress().equals(p.getString("address","")))return;
   NotificationManager nm=c.getSystemService(NotificationManager.class);
   Main a=owner.get();
   if(BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(i.getAction())){
    Plus.park(c);nm.cancel(ID);if(a!=null&&p.getBoolean("exit",false))a.finish();return;
   }
   if(!BluetoothDevice.ACTION_ACL_CONNECTED.equals(i.getAction())||!p.getBoolean("launch",false)||a!=null&&a.active)return;
   Intent open=new Intent(c,Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
   if(nm.areNotificationsEnabled()){
    nm.createNotificationChannel(new NotificationChannel("car","Teyp bağlantısı",NotificationManager.IMPORTANCE_DEFAULT));
    nm.notify(ID,new Notification.Builder(c,"car").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("131 Performance").setContentText("Teyp bağlandı • Kumandayı aç").setAutoCancel(true).setTimeoutAfter(90000).setContentIntent(PendingIntent.getActivity(c,ID,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE)).build());
   }
   if(Settings.canDrawOverlays(c))c.startActivity(open);
  }catch(Exception ignored){}
 }
}
