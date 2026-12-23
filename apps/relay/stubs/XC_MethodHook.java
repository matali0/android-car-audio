package de.robv.android.xposed;
public abstract class XC_MethodHook {
 public class Unhook {}
 public static class MethodHookParam { public Object thisObject; public Object[] args; public boolean hasThrowable(){return false;} }
 protected void beforeHookedMethod(MethodHookParam p) throws Throwable {}
 protected void afterHookedMethod(MethodHookParam p) throws Throwable {}
}
