package tr.ma.performans131;
import java.util.*;
final class Analysis {
 static final int N=4800,R=48000;
 static final int[] F={80,100,130,160,200,250,400,530,700,940,1250,1650,3000,3800,4700,5900,7400,9200};
 static double median(double[] a){Arrays.sort(a);return (a[a.length/2]+a[(a.length-1)/2])/2;}
 static double db(double p){return 10*Math.log10(Math.max(1e-12,p));}
 static int step(double deviation){
  if(Math.abs(deviation)<2.5)return 0;
  return (deviation>0?-1:1)*(Math.abs(deviation)>=6?2:1);
 }
 static double[] spectrum(short[] x){
  double[] a=new double[F.length];int clipped=0;
  for(short v:x)if(Math.abs((int)v)>32500)clipped++;
  if(clipped>4)throw new IllegalArgumentException("Mikrofon aşırı yükleniyor. Sesi azalt.");
  for(int i=0;i<a.length;i++){
   double c=2*Math.cos(2*Math.PI*F[i]/R),u=0,v=0;
   for(short s:x){double t=s+c*u-v;v=u;u=t;}
   a[i]=(u*u+v*v-c*u*v)*4/((double)N*N*32768*32768);
  }
  return a;
 }
 // The multitone repeats every N samples. Average aligned periods before
 // measuring power so uncorrelated cabin noise cancels out.
 static double[] coherent(short[][] frames){
  double[][] bins=new double[frames.length/4][];
  for(int group=0;group<bins.length;group++){
   short[] sum=new short[N];
   for(int j=0;j<N;j++){
    int s=0;
    for(int k=0;k<4;k++)s+=frames[group*4+k][j];
    sum[j]=(short)Math.round(s/4.0);
   }
   bins[group]=spectrum(sum);
  }
  return mean(bins);
 }
 static double[] mean(double[][] frames){
  double[] a=new double[F.length];
  for(int j=0;j<a.length;j++){
   double[] q=new double[frames.length];for(int i=0;i<q.length;i++)q[i]=frames[i][j];
   a[j]=median(q);
  }return a;
 }
 static double[] bands(double[] a){
  double[] b=new double[3];
  for(int j=0;j<3;j++)b[j]=db(median(Arrays.copyOfRange(a,6*j,6*j+6)));
  return b;
 }
 static short[] tone(){
  short[] q=new short[54*N];
  double[] period=new double[N];
  for(int i=0;i<N;i++)for(int j=0;j<F.length;j++)period[i]+=Math.sin(2*Math.PI*F[j]*i/R+j*j*0.73)*270;
  for(int i=0;i<q.length;i++)q[i]=(short)(period[i%N]*Math.min(1,Math.min(i,q.length-1-i)/(3.0*N)));
  return q;
 }
 static String levelDb(double[] noise,double[] a,double[] b){
  int good=0;double x=0,y=0;
  for(int j=0;j<F.length;j++){
   if(Math.min(a[j],b[j])<=Math.max(1e-11,noise[j]*10))continue;
   good++;x+=a[j]-noise[j];y+=b[j]-noise[j];
  }
  if(good<6||Math.abs(db(x)-db(y))>3)return "null";
  return Double.toString(db((x+y)/2));
 }
 // Evaluate the existing samples again with longer integration for weak bands.
 // All generated frequencies repeat at the 100 ms frame boundary.
 static double[] integrate(short[][] frames){
  short[] avg=new short[N];
  for(int j=0;j<N;j++){
   int total=0;
   for(short[] frame:frames)total+=frame[j];
   avg[j]=(short)Math.round(total/(double)frames.length);
  }
  return spectrum(avg);
 }
 static double[] reliable(double[] noise,double[] a,double[] b){
  double[] x=bands(a),y=bands(b);
  for(int i=0;i<3;i++){
   int good=0;
   for(int j=6*i;j<6*i+6;j++)
    if(Math.min(a[j],b[j])>Math.max(1e-11,noise[j]*12))good++;
   x[i]=good>=4&&Math.abs(x[i]-y[i])<=3?(x[i]+y[i])/2:Double.NaN;
  }
  return x;
 }
 static double difference(double[] bands,int i){
  double v=bands[i]-bands[1];
  return Math.abs(v)<=17?v:Double.NaN;
 }
 static String result(double bass,double treble){
  if(Double.isNaN(bass)&&Double.isNaN(treble))
   throw new IllegalArgumentException("Bas ve tiz için güvenilir sinyal yok.");
  return (Double.isNaN(bass)?"null":Long.toString(Math.round(bass)))+","+
         (Double.isNaN(treble)?"null":Long.toString(Math.round(treble)))+","+
         (Double.isNaN(bass)?0:step(bass))+","+(Double.isNaN(treble)?0:step(treble));
 }
 static String estimate(double[] noise,double[] a,double[] b){
  double[] x=reliable(noise,a,b);
  if(Double.isNaN(x[1]))throw new IllegalArgumentException("Orta frekans referansı yetersiz.");
  return result(difference(x,0),difference(x,2));
 }
 static String estimateFrames(short[][] noise,short[][] a,short[][] b){
  double[] x=reliable(coherent(noise),coherent(a),coherent(b));
  double bass=difference(x,0),treble=difference(x,2);
  if(Double.isNaN(bass)||Double.isNaN(treble)){
   double[] y=reliable(integrate(noise),integrate(a),integrate(b));
   if(Double.isNaN(x[1])&&Double.isNaN(y[1]))
    throw new IllegalArgumentException("Orta frekans referansı yetersiz.");
   // Never mix two integration lengths within one relative measurement.
   if(Double.isNaN(x[0])||Double.isNaN(x[1]))bass=difference(y,0);
   if(Double.isNaN(x[2])||Double.isNaN(x[1]))treble=difference(y,2);
  }
  return result(bass,treble);
 }
}
