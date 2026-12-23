package tr.ma.pocorelay;
import android.bluetooth.BluetoothDevice;
import android.os.*;
import android.util.Log;
import java.lang.reflect.*;
import java.util.*;
import de.robv.android.xposed.*;
import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;
public final class Relay implements IXposedHookLoadPackage {
 private static final String TAG="PocoHfp";
 private final Map<Object,Object> issued=Collections.synchronizedMap(new WeakHashMap<Object,Object>());
 private final Map<Object,Object> restore=Collections.synchronizedMap(new WeakHashMap<Object,Object>());
 static Field field(Class<?> c,String n)throws Exception {Field f=c.getDeclaredField(n);f.setAccessible(true);return f;}
 static boolean eligible(boolean local,int count,boolean outgoing,boolean multi,int state,int ev,boolean allowed,boolean accepted){
  return local&&count==1&&outgoing&&!multi&&(state==0||state==2||state==3)&&ev>=2&&ev<=4&&allowed&&!accepted;
 }
 public void handleLoadPackage(LoadPackageParam p){
  if(!"com.android.bluetooth".equals(p.packageName)||!"com.android.bluetooth".equals(p.processName)||
    !"haotian".equals(Build.DEVICE)||!"OS3.0.308.0.WOBCNXM".equals(Build.VERSION.INCREMENTAL))return;
  try {
   String pkg="com.android.bluetooth.hfpclient.";
   Class<?> sm=p.classLoader.loadClass(pkg+"HeadsetClientStateMachine"), connected=p.classLoader.loadClass(sm.getName()+"$Connected"), call=p.classLoader.loadClass(pkg+"HfpClientCall");
   Field outer=field(connected,"this$0"), calls=field(sm,"mCalls"), cur=field(sm,"mCurrentDevice"),accept=field(sm,"mAcceptCall"),route=field(sm,"mAudioRouteAllowed");
   Field outgoing=field(call,"mOutgoing"),state=field(call,"mState"),multi=field(call,"mMultiParty"),dev=field(call,"mDevice"),uuid=field(call,"mUUID");
   int dial=field(sm,"DIAL_NUMBER").getInt(null);
   if(dial!=10)return;
   Method msg=connected.getDeclaredMethod("processMessage",Message.class);
   Method audio=connected.getDeclaredMethod("processAudioEvent",int.class,BluetoothDevice.class);
   XposedBridge.hookMethod(msg,new XC_MethodHook(){
    protected void afterHookedMethod(MethodHookParam h){
     try{
      Message m=(Message)h.args[0];if(m.what!=dial)return;
      Object s=outer.get(h.thisObject);issued.remove(s);
      if(h.hasThrowable()||!call.isInstance(m.obj)||!outgoing.getBoolean(m.obj)||multi.getBoolean(m.obj))return;
      BluetoothDevice d=(BluetoothDevice)cur.get(s);
      if(d==null||!d.equals(dev.get(m.obj))||(!"@PEER_SUFFIX@".isEmpty()&&!d.getAddress().endsWith(":@PEER_SUFFIX@"))||d.getBondState()!=12||!"POCO X3 NFC".equalsIgnoreCase(d.getName()))return;
      Map<?,?> live=(Map<?,?>)calls.get(s);
      if(live.size()==1&&live.get(-1)==m.obj&&uuid.get(m.obj)!=null){issued.put(s,uuid.get(m.obj));Log.i(TAG,"LOCAL_DIAL");}
     }catch(Throwable e){Log.w(TAG,"Dial check unavailable");}
    }
   });
   XposedBridge.hookMethod(audio,new XC_MethodHook(){
    protected void beforeHookedMethod(MethodHookParam h){
     try{
      Object s=outer.get(h.thisObject),id=issued.get(s);if(id==null)return;
      int ev=(Integer)h.args[0];if(ev<2||ev>4)return;
      Map<?,?> live=(Map<?,?>)calls.get(s);
      if(live.size()!=1)return;
      Object c=live.values().iterator().next();
      if(!call.isInstance(c)||!id.equals(uuid.get(c))||!h.args[1].equals(cur.get(s))||!h.args[1].equals(dev.get(c)))return;
      if(!eligible(true,live.size(),outgoing.getBoolean(c),multi.getBoolean(c),state.getInt(c),ev,route.getBoolean(s),accept.getBoolean(s)))return;
      restore.put(h,s);accept.setBoolean(s,true);Log.i(TAG,"LOCAL_AUDIO");
     }catch(Throwable e){Log.w(TAG,"Audio check unavailable");}
    }
    protected void afterHookedMethod(MethodHookParam h){
     Object s=restore.remove(h);if(s!=null)try{accept.setBoolean(s,false);issued.remove(s);}catch(Throwable e){Log.w(TAG,"Restore failed");}
    }
   });
   Log.i(TAG,"READY");
  } catch(Throwable e){Log.w(TAG,"Unavailable "+e.getClass().getSimpleName());}
 }
}
