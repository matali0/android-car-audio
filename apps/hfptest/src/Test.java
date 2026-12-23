package tr.ma.hfptest;
import android.app.*;
import android.os.*;
import android.bluetooth.*;
import android.telecom.*;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;
import android.view.*;
import java.util.*;
import java.lang.reflect.*;
public class Test extends Activity implements BluetoothProfile.ServiceListener {
 static final int HF=16, green=0xff62ebbf, white=0xfff5f7ff, gray=0xffb4c2d6, bg=0xff0c1420;
 static final String READ="android.permission.READ_PHONE_STATE", CONNECT="android.permission.BLUETOOTH_CONNECT", SCAN="android.permission.BLUETOOTH_SCAN";
 BluetoothAdapter bt; BluetoothDevice peer; BluetoothProfile profile;
 Handler handler=new Handler(Looper.getMainLooper());
 LinearLayout panel; TextView name,status,result; Button link,drop,verify;
 boolean pending,started,closed; long until; int steady;
 static final String ACTION="android.bluetooth.headsetclient.profile.action.";
 TextView events;
 Button pickup;
 boolean listening;
 ArrayDeque<String> history=new ArrayDeque<>();
 void note(String line){
  if(history.size()>=5)history.removeFirst();
  history.addLast(android.text.format.DateFormat.format("HH:mm:ss",System.currentTimeMillis())+"   "+line);
  events.setText(android.text.TextUtils.join("\n",history));
 }
 final android.content.BroadcastReceiver receiver=new android.content.BroadcastReceiver(){
  public void onReceive(android.content.Context ctx,android.content.Intent i){
   try{
    if(peer==null||!peer.equals(i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)))return;
    if((ACTION+"PHONE_CALL_STATE").equals(i.getAction())){
     int v=i.getIntExtra("android.bluetooth.profile.extra.PHONE_CALL_STATE",-1);
     if(v==0||v==1)note(v==0?"Çağrı bildirimi · POCO":"Çağrı bildirimi · 15 Pro");
    }else if((ACTION+"AUDIO_STATE_CHANGED").equals(i.getAction())){
     int v=i.getIntExtra(BluetoothProfile.EXTRA_STATE,-1);
     if(v>=0&&v<=2)note(new String[]{"Ses kanalı kapalı","Ses kanalı açılıyor","Ses kanalı açık"}[v]);
    }
   }catch(RuntimeException ignored){}
  }
 };
 protected void onStart(){
  super.onStart();
  android.content.IntentFilter f=new android.content.IntentFilter(ACTION+"PHONE_CALL_STATE");
  f.addAction(ACTION+"AUDIO_STATE_CHANGED");
  try{
   if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,f,"android.permission.BLUETOOTH_PRIVILEGED",null,android.content.Context.RECEIVER_EXPORTED);
   else registerReceiver(receiver,f,"android.permission.BLUETOOTH_PRIVILEGED",null);
   listening=true;
  }catch(RuntimeException e){note("Bildirimler alınamıyor");}
 }
 protected void onStop(){
  if(listening){unregisterReceiver(receiver);listening=false;}
  super.onStop();
 }
 void ask(){
  if(peer==null||profile==null||pending)return;
  final BluetoothDevice target=peer;
  new AlertDialog.Builder(this).setTitle("Çağrıyı al")
   .setMessage("POCO’da tek bir bekletilmiş veya gelen çağrı varsa kullan. Bu işlem gelen çağrıyı yanıtlayabilir ve mikrofonu açabilir. Başka bir görüşme varsa iptal et.")
   .setNegativeButton("İptal",null).setPositiveButton("Yanıtla / Sürdür",(d,w)->{
    try{
     if(pending||profile==null||!target.equals(peer)||target.getBondState()!=BluetoothDevice.BOND_BONDED||observe()!=2){note("HFP bağlantısını kontrol et");return;}
     Object ok=profile.getClass().getMethod("acceptCall",BluetoothDevice.class,int.class).invoke(profile,target,0);
     note(Boolean.TRUE.equals(ok)?"Çağrı isteği gönderildi":"Çağrı isteği reddedildi");
    }catch(Exception e){note("Çağrı komutu başarısız");error(e);}
   }).show();
 }
 int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 <V extends View> V add(V v,int top){
  LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);panel.addView(v,p);return v;
 }
 TextView text(String s,int size,int color,int gap){
  TextView t=add(new TextView(this),gap); t.setTextColor(color); t.setTextSize(size);t.setText(s);t.setLineSpacing(dp(3),1);return t;
 }
 Button button(String s,boolean main,View.OnClickListener l){
  Button b=add(new Button(this),12);b.setText(s);b.setAllCaps(false);b.setTextSize(16);b.setTextColor(main?bg:white);
  GradientDrawable shape=new GradientDrawable();shape.setColor(main?green:0xff203044);shape.setCornerRadius(dp(17));
  b.setBackground(shape);b.setMinHeight(dp(54));b.setOnClickListener(l);return b;
 }
 void enable(Button b,boolean on){b.setEnabled(on);b.setAlpha(on?1f:.42f);}
 void controls(){
  boolean ok=profile!=null&&peer!=null&&!pending;
  enable(pickup,ok);enable(link,ok);enable(drop,ok);enable(verify,peer!=null);
 }
 public void onCreate(Bundle b){
  super.onCreate(b);getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  ScrollView root=new ScrollView(this); root.setBackgroundColor(bg);
  panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(22),dp(24),dp(22),dp(30));root.addView(panel);setContentView(root);
  text("131   /   HFP TEST     1.2",14,green,0);
  text("Telefon bağlantısı",28,white,14);
  name=text("Eşleşmiş telefon aranıyor…",18,gray,8);
  status=text("Hazırlanıyor…",18,green,20);
  result=text("Tek bir POCO X3 NFC eşleşmesi gerekli.",15,gray,8);
  text("SON OLAYLAR",13,green,16);
  events=text("Bu ekran açıkken gelen bildirimler burada görünür.",15,white,5);
  events.setMinLines(2);
  pickup=button("Yanıtla / Bekletilen çağrıyı sürdür",false,v->ask());
  text("Yalnızca tek bir gelen veya bekletilmiş çağrı için kullan.",14,gray,7);
  text("Bağlanınca Android, giden aramalar için bu telefonu varsayılan hat olarak seçebilir. Test arama yapmaz.",15,white,20);
  link=button("HFP bağla",true,v->act(true));
  drop=button("HFP bağlantısını kes",false,v->act(false));
  verify=button("Arama hesabını kontrol et",false,v->{
   if(checkSelfPermission(READ)!=0)requestPermissions(new String[]{READ},2);else checkAccount();
  });
  text("İsteğe bağlı telefon izni, seçilen cihazın Android arama hesapları arasında olup olmadığını kontrol eder.",14,gray,9);
  button("Yenile",false,v->{if(!pending)load();});
  controls();bt=BluetoothAdapter.getDefaultAdapter();load();
 }
 void load(){
  peer=null;controls();
  if(bt==null){status.setText("Bluetooth bulunamadı");return;}
  if(Build.VERSION.SDK_INT>=31&&(checkSelfPermission(CONNECT)!=0||checkSelfPermission(SCAN)!=0)){
   status.setText("Yakındaki cihazlar izni gerekli");requestPermissions(new String[]{CONNECT,SCAN},1);return;
  }
  try{
   if(!bt.isEnabled()){status.setText("Bluetooth’u açıp Yenile’ye dokun.");return;}
   ArrayList<BluetoothDevice> found=new ArrayList<>();
   String suffix="@PEER_SUFFIX@";
   for(BluetoothDevice d:bt.getBondedDevices()){
    if("POCO X3 NFC".equalsIgnoreCase(d.getName()) && (suffix.isEmpty() || d.getAddress().endsWith(":"+suffix)))found.add(d);
   }
   if(found.size()!=1){name.setText("POCO X3 NFC eşleşme sayısı "+found.size());status.setText("Tek bir telefon doğrulanamadı");return;}
   BluetoothDevice d=found.get(0);String label=d.getName();
   name.setText((label==null?"İsimsiz telefon":label)+"  ·  "+d.getAddress().substring(12));peer=d;
   if(profile!=null){ready();return;}
   status.setText("HFP servisi bekleniyor…");
   if(!started)started=bt.getProfileProxy(this,this,HF);
   if(!started)status.setText("HFP profili kullanılamıyor");
   handler.postDelayed(()->{if(profile==null&&peer!=null)status.setText("HFP servisi yanıt vermedi");},6000);
  }catch(Exception e){error(e);}
 }
 void ready(){controls();status.setText("HFP servisi hazır");result.setText("Telefon adını kontrol edip HFP bağla’ya dokun.");observe();}
 public void onServiceConnected(int id,BluetoothProfile p){
  if(closed){bt.closeProfileProxy(id,p);return;}profile=p;if(peer!=null)ready();
 }
 public void onServiceDisconnected(int id){profile=null;pending=false;controls();status.setText("HFP servisi kapandı");}
 public void onRequestPermissionsResult(int code,String[] ps,int[] grants){
  if(code==2){if(checkSelfPermission(READ)==0)checkAccount();else result.setText("Hesap kontrolü için izin verilmedi.");return;}
  if(checkSelfPermission(CONNECT)==0&&checkSelfPermission(SCAN)==0)load();
  else status.setText("Yakındaki cihazlar izni gerekli. İzin verdikten sonra Yenile’ye dokun.");
 }
 void checkAccount(){
  if(peer==null)return;
  try{
   for(PhoneAccountHandle h:getSystemService(TelecomManager.class).getCallCapablePhoneAccounts()){
    if(h.getComponentName().getPackageName().equals("com.android.bluetooth")&&h.getComponentName().getClassName().endsWith(".HfpClientConnectionService")&&peer.getAddress().equalsIgnoreCase(h.getId())){
     result.setText("POCO için Bluetooth arama hesabı doğrulandı. Görüşme sesi henüz sınanmadı.");return;
    }
   }
   result.setText("POCO için görünür bir HFP arama hesabı bulunamadı.");
  }catch(Exception e){result.setText("Hesap kontrolü yapılamadı · "+e.getClass().getSimpleName());}
 }
 void error(Exception e){
  pending=false;controls();Throwable t=e instanceof InvocationTargetException?e.getCause():e;
  status.setText("İşlem tamamlanamadı");
  result.setText(t instanceof NoSuchMethodException?"Android bu bağlantı yöntemini sunmadı.":t instanceof SecurityException?"Android işlemi reddetti · SecurityException":e.getClass().getSimpleName());
 }
 void act(boolean connect){
  if(pending||profile==null||peer==null)return;
  try{
   if(peer.getBondState()!=BluetoothDevice.BOND_BONDED){status.setText("Eşleşme bulunamadı");return;}
   Object accepted=profile.getClass().getMethod(connect?"connect":"disconnect",BluetoothDevice.class).invoke(profile,peer);
   if(!Boolean.TRUE.equals(accepted)){status.setText("HFP isteği kabul edilmedi");result.setText("Servis false döndürdü.");return;}
   pending=true;steady=0;controls();until=SystemClock.elapsedRealtime()+12000;
   result.setText(connect?"Bağlantı isteği gönderildi.":"Kesme isteği gönderildi.");watch(connect);
  }catch(Exception e){error(e);}
 }
 int observe(){
  if(profile==null||peer==null)return -1;
  int n=-1;boolean specific=true;
  try{n=profile.getConnectionState(peer);}catch(Exception e){
   specific=false;try{n=bt.getProfileConnectionState(HF);}catch(Exception ignored){}
  }
  String[] names={"Bağlı değil","Bağlanıyor…","Bağlı","Ayrılıyor…"};
  status.setText((specific?"POCO":"Genel HFP")+" · "+(n>=0&&n<4?names[n]:"Durum okunamadı"));
  return n;
 }
 void watch(boolean connect){
  if(!pending||closed)return;
  int n=observe();
  steady=n==(connect?2:0)?steady+1:0;
  if(steady>=5||SystemClock.elapsedRealtime()>=until){
   pending=false;controls();
   if(steady<5)result.setText("12 saniyede doğrulanamadı. Yenile ile tekrar kontrol et.");
   else result.setText(connect?"Telefonu doğrulamak için arama hesabını kontrol et.":"HFP bağlantısı kapandı.");
   return;
  }
  handler.postDelayed(()->watch(connect),500);
 }
 protected void onDestroy(){
  closed=true;handler.removeCallbacksAndMessages(null);
  if(profile!=null)try{bt.closeProfileProxy(HF,profile);}catch(Exception ignored){}
  super.onDestroy();
 }
}
