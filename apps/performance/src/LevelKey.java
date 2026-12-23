package tr.ma.performans131;
final class LevelKey {
 static int next(int raw,int max,int direction,int[] table){
  if(max<1)return 0;
  if(raw<=0&&direction<0||raw>=max&&direction>0)return raw;
  double pos=raw*100.0/max;
  int current=raw==0?0:raw==max?100:1;
  if(raw>at(1,max,table)&&raw<max){
   int best=Integer.MAX_VALUE;
   for(int i=1;i<100;i++){
    int d=Math.abs(raw-at(i,max,table));
    if(d<best||d==best&&Math.abs(i-pos)<Math.abs(current-pos)){current=i;best=d;}
   }
  }
  if(raw==at(50,max,table)&&raw>at(1,max,table)&&raw<max)current=50;
  int want=at(current+direction,max,table);
  return direction>0?Math.min(max,Math.max(raw+1,want)):Math.max(0,Math.min(raw-1,want));
 }
 static int at(int i,int max,int[] table){
  if(i<=0)return 0;
  if(i>=100)return max;
  if(table!=null&&table[100]==max)return table[i];
  return Math.max(1,Math.min(max-1,(int)Math.round(i*max/100.0)));
 }
}
