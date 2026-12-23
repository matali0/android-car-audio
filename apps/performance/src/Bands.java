package tr.ma.performans131;
final class Bands {
 final int[] levels=new int[24];
 final double[] real,imag,window;
 Bands(int n){
  real=new double[n];imag=new double[n];window=new double[n];
  for(int i=0;i<n;i++)window[i]=.5-.5*Math.cos(2*Math.PI*i/(n-1));
 }
 boolean read(byte[] data,boolean wave){
  int n=real.length;
  if(wave){
   double mean=0;for(byte b:data)mean+=b&255;mean/=n;
   for(int i=0;i<n;i++){real[i]=((data[i]&255)-mean)*window[i];imag[i]=0;}
   for(int i=1,j=0;i<n;i++){
    int b=n>>1;while((j&b)!=0){j^=b;b>>=1;}j^=b;
    if(i<j){double a=real[i];real[i]=real[j];real[j]=a;}
   }
   for(int size=2;size<=n;size*=2){
    double cs=Math.cos(2*Math.PI/size),sn=-Math.sin(2*Math.PI/size);
    for(int base=0;base<n;base+=size){
     double u=1,v=0;
     for(int a=base;a<base+size/2;a++){
      int b=a+size/2;
      double x=u*real[b]-v*imag[b],y=u*imag[b]+v*real[b];
      real[b]=real[a]-x;imag[b]=imag[a]-y;real[a]+=x;imag[a]+=y;
      double t=u*cs-v*sn;v=v*cs+u*sn;u=t;
     }
    }
   }
  }
  int lo=1;boolean signal=false;
  for(int j=0;j<24;j++){
   int hi=Math.min(n/2,Math.max(lo+1,(int)Math.round(Math.pow(n/2.,(j+1)/24.))));
   double peak=0;
   for(int k=lo;k<hi;k++)peak=Math.max(peak,wave?4*Math.hypot(real[k],imag[k])/n:Math.hypot(data[k*2],data[k*2+1]));
   if(peak<.45)peak=0;
   levels[j]=Math.min(100,(int)(100*Math.log1p(peak)/Math.log(100)));
   if(levels[j]>0)signal=true;
   lo=hi;
  }
  return signal;
 }
}
