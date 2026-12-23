package tr.ma.performans131;
import android.bluetooth.*;
import android.os.*;
import android.webkit.JavascriptInterface;
import java.io.*;
import java.util.*;
import org.json.*;

public final class Obd {
 final Home m;
 volatile BluetoothSocket connection;
 volatile int generation;
 Map<String,BluetoothDevice> paired=new HashMap<>();
 Obd(Home a){m=a;}
 @JavascriptInterface public void devices(){m.h.post(()->{
  if(!m.visible)return;
  if(Build.VERSION.SDK_INT>=31&&m.checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=0){
   m.requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},71);return;
  }
  paired.clear();JSONArray list=new JSONArray();
  try{
   BluetoothAdapter adapter=m.getSystemService(BluetoothManager.class).getAdapter();
   if(adapter!=null&&adapter.isEnabled())for(BluetoothDevice d:adapter.getBondedDevices()){
    if(d.getType()==BluetoothDevice.DEVICE_TYPE_LE)continue;
    String addr=d.getAddress();paired.put(addr,d);list.put(new JSONArray().put(addr).put(d.getName()==null?addr:d.getName()+" · "+addr.substring(12)));
   }
  }catch(Exception ignored){}
  m.js("obdList("+list+")");
 });}
 void stop(){
  generation++;BluetoothSocket old=connection;connection=null;
  if(old!=null)try{old.close();}catch(Exception ignored){}
 }
 @JavascriptInterface public void disconnect(){m.h.post(this::stop);}
 @JavascriptInterface public void start(String address){m.h.post(()->{
  if(!m.visible||!paired.containsKey(address))return;
  stop();int id=generation;
  try{
   BluetoothSocket s=paired.get(address).createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"));
   connection=s;
   new Thread(()->read(id,s),"ELM327").start();
  }catch(Exception e){m.js("obdStatus('Adaptör açılamadı')");}
 });}
 String ask(BluetoothSocket s,String command,int ms)throws Exception{
  OutputStream out=s.getOutputStream();InputStream in=s.getInputStream();
  out.write((command+"\r").getBytes("US-ASCII"));out.flush();
  StringBuilder str=new StringBuilder();
  long end=SystemClock.elapsedRealtime()+ms;
  while(connection==s&&SystemClock.elapsedRealtime()<end&&str.length()<4096){
   if(in.available()==0){Thread.sleep(20);continue;}
   int c=in.read();if(c<0)break;if(c==62)return str.toString();str.append((char)c);
  }
  throw new IOException();
 }
 void read(int id,BluetoothSocket s){
  try{
   s.connect();
   ask(s,"ATI",3000);
   for(String cmd:new String[]{"ATE0","ATH0","ATSP0"})if(!ask(s,cmd,2500).contains("OK"))throw new IOException();
   ask(s,"0100",15000);
   int miss=0,temp=-999;
   for(int i=0;id==generation;i++){
    int rpm=Gauge.decode(ask(s,"010C",3500),12),speed=Gauge.decode(ask(s,"010D",3500),13);
    if(i%5==0)temp=Gauge.decode(ask(s,"0105",3500),5);
    if(rpm==-999&&speed==-999&&temp==-999){if(++miss>=3)throw new IOException();}else miss=0;
    String data="obdData("+rpm+","+speed+","+temp+")";
    m.h.post(()->{if(id==generation)m.js(data);});
    Thread.sleep(380);
   }
  }catch(Exception e){m.h.post(()->{if(id==generation){stop();m.js("obdStatus('Bağlantı kurulamadı veya veri kesildi. Adaptörü ve kontağı kontrol et.')");}});}
  finally{try{s.close();}catch(Exception ignored){}}
 }
}
