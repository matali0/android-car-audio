package tr.ma.performans131;
import android.service.notification.*;
import android.app.Notification;
public class Now extends NotificationListenerService {
 static volatile Now current;
 public void onListenerConnected(){current=this;}
 public void onListenerDisconnected(){current=null;}
 public void onDestroy(){if(current==this)current=null;super.onDestroy();}
 boolean navigation(){
  try{StatusBarNotification[] rows=getActiveNotifications();
   if(rows!=null)for(StatusBarNotification s:rows){
    String p=s.getPackageName();
    if(s.isOngoing()&&("navigation".equals(s.getNotification().category)||
     p.equals("com.waze")||p.equals("ru.yandex.yandexnavi")||p.equals("com.google.android.apps.maps")&&"navigation".equalsIgnoreCase(s.getNotification().getChannelId())))return true;
   }
  }catch(Exception ignored){}return false;
 }
}
