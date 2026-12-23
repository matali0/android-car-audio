package tr.ma.performans131;
import android.bluetooth.*;
import android.content.Context;
import android.graphics.drawable.Icon;
import android.media.AudioDeviceInfo;
import android.speech.SpeechRecognizer;
import android.view.*;
final class Modern {
 static final class V28 {
  static String address(AudioDeviceInfo d){return d.getAddress();}
  static boolean bitmap(Icon i){return i.getType()==Icon.TYPE_BITMAP||i.getType()==Icon.TYPE_ADAPTIVE_BITMAP;}
 }
 static final class V30 {
  static void bars(Window w,boolean full){
   WindowInsetsController bars=w.getInsetsController();
   if(bars==null)return;
   if(full){
    bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
    bars.hide(WindowInsets.Type.systemBars());
   }else{
    bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_DEFAULT);
    bars.show(WindowInsets.Type.systemBars());
   }
   w.getDecorView().requestApplyInsets();
  }
  static void setup(Main m,View box){
   m.getWindow().setDecorFitsSystemWindows(false);
   box.setOnApplyWindowInsetsListener((v,in)->{
    android.graphics.Insets a=in.getInsets(((m.fullscreen||m.plus!=null&&m.plus.cockpit)?0:WindowInsets.Type.systemBars())|WindowInsets.Type.displayCutout());
    v.setPadding(a.left,a.top,a.right,a.bottom);return WindowInsets.CONSUMED;
   });
  }
 }
 static final class V31 {
  static boolean local(Context c){return SpeechRecognizer.isOnDeviceRecognitionAvailable(c);}
  static SpeechRecognizer speech(Context c){return SpeechRecognizer.createOnDeviceSpeechRecognizer(c);}
 }
 static final class V33 {
  static BluetoothDevice device(BluetoothAdapter a,String addr){return a.getRemoteLeDevice(addr,1);}
 }
}
