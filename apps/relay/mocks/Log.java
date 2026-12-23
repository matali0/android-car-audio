package android.util; public class Log { public static int i(String t,String m){System.out.println(m);return 1;}public static int w(String t,String m){throw new Error(m);}}
