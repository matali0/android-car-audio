package de.robv.android.xposed;
import com.android.bluetooth.hfpclient.*;import tr.ma.pocorelay.Relay;import de.robv.android.xposed.callbacks.XC_LoadPackage.LoadPackageParam;
public class XposedBridge{
 static XC_MethodHook msg,audio;
 public static XC_MethodHook.Unhook hookMethod(java.lang.reflect.Member m,XC_MethodHook h){if(m.getName().equals("processMessage"))msg=h;else audio=h;return null;}
 public static void main(String[] args)throws Throwable{
 LoadPackageParam p=new LoadPackageParam();p.processName=p.packageName="com.android.bluetooth";p.classLoader=Relay.class.getClassLoader();
 new Relay().handleLoadPackage(p);HeadsetClientStateMachine sm=new HeadsetClientStateMachine();
 XC_MethodHook.MethodHookParam a=new XC_MethodHook.MethodHookParam(),b=new XC_MethodHook.MethodHookParam();
 a.thisObject=b.thisObject=sm.new Connected();a.args=new Object[]{sm.msg()};b.args=new Object[]{3,sm.mCurrentDevice};
 audio.beforeHookedMethod(b);assert !sm.mAcceptCall;
 msg.afterHookedMethod(a);sm.mAudioRouteAllowed=false;audio.beforeHookedMethod(b);assert !sm.mAcceptCall;
 sm.mAudioRouteAllowed=true;audio.beforeHookedMethod(b);assert sm.mAcceptCall;audio.afterHookedMethod(b);assert !sm.mAcceptCall;
 audio.beforeHookedMethod(b);assert !sm.mAcceptCall;
 msg.afterHookedMethod(a);sm.msg();audio.beforeHookedMethod(b);assert !sm.mAcceptCall;
 System.out.println("PASS");}
}
