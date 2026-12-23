package tr.ma.performans131;

final class Gauge {
 static int decode(String answer,int pid){
  String prefix=pid==12?"410C":pid==13?"410D":"4105";
  int digits=pid==12?4:2;
  for(String line:answer.toUpperCase(java.util.Locale.ROOT).split("[\\r\\n]+")){
   String s=line.replace(" ","").trim();
   if(!s.startsWith(prefix)||s.length()<4+digits)continue;
   try{
    int raw=Integer.parseInt(s.substring(4,4+digits),16);
    return pid==12?raw/4:pid==5?raw-40:raw;
   }catch(NumberFormatException ignored){}
  }
  return -999;
 }
}
