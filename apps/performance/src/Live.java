package tr.ma.performans131;
import android.media.audiofx.Visualizer;
import android.media.AudioManager;
import java.util.Arrays;

// Compare broad bands over multiple seconds, not individual Bluetooth frames.
final class Live {
 Visualizer tap;
 byte[] wave;
 Bands ref;
 int frames,paired,clipped,playing,hash;
 double low,high,rms;
 Live(){
  try{
   tap=new Visualizer(0);
   int n=Math.min(1024,Visualizer.getCaptureSizeRange()[1]);
   if(tap.setCaptureSize(n)!=0||tap.setEnabled(true)!=0)throw new IllegalStateException();
   wave=new byte[n];ref=new Bands(n);
  }catch(Throwable e){close();}
 }
 void close(){if(tap!=null){try{tap.release();}catch(Throwable ignored){}tap=null;}}
 static double energy(Bands b,int rate,int lo,int hi){
  double sum=0;int n=b.real.length;
  for(int k=Math.max(1,(lo*n+rate-1)/rate);k<n/2&&k*rate<hi*n;k++)
   sum+=b.real[k]*b.real[k]+b.imag[k]*b.imag[k];
  return sum/(n*(double)n);
 }
 static double ratio(double a,double b){return Math.max(-24,Math.min(24,10*Math.log10((a+.01)/(b+.01))));}
 void accept(Drive d,short[] raw,int n){
  double p=0;int cuts=0;
  for(int i=0;i<n;i++){double x=raw[i];p+=x*x;if(Math.abs(x)>32500)cuts++;}
  rms+=p/n;if(cuts>n/100)clipped++;
  boolean active=d.audio.isMusicActive();
  if(active)playing++;
  if(active&&tap!=null&&p/n>64)try{
   if(tap.getWaveForm(wave)==0&&Arrays.hashCode(wave)!=hash&&ref.read(wave,true)){
    hash=Arrays.hashCode(wave);
    int rate=tap.getSamplingRate()/1000;
    if(rate>=16000){
     double mid=energy(d.bands,16000,400,1800),base=energy(ref,rate,400,1800);
     if(mid>2&&base>2){
      low+=ratio(energy(d.bands,16000,80,260),mid)-ratio(energy(ref,rate,80,260),base);
      high+=ratio(energy(d.bands,16000,3000,7000),mid)-ratio(energy(ref,rate,3000,7000),base);
      paired++;
     }
    }
   }
  }catch(Throwable ignored){close();}
  if(++frames<64)return;
  int db=(int)Math.round(10*Math.log10(1+rms/frames)-90.31);
  d.emit("listenWindow("+playing+","+paired+","+Math.round(low/Math.max(1,paired))+","+Math.round(high/Math.max(1,paired))+","+clipped+","+db+")");
  frames=paired=playing=clipped=0;low=high=rms=0;
 }
}
