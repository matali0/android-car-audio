package tr.ma.performans131;
import android.media.*;
import android.os.*;
import org.json.JSONObject;
import static tr.ma.performans131.Analysis.*;

final class Cabin implements Runnable {
 final Main m;
 volatile boolean cancel;boolean scan;
 AudioManager monitor;int level;
 Cabin(Main a){m=a;}
 void progress(String s){m.h.post(()->{if(m.job==this)m.js("eqNote("+JSONObject.quote(s)+")");});}
 void check(boolean ok,String why){if(!ok)throw new IllegalArgumentException(why);}
 short[][] sample(AudioRecord r,int frames,AudioTrack t){
  short[][] q=new short[frames][N];
  for(int i=0;i<frames;i++){
   short[] data=q[i];check(!cancel,"İptal edildi");
   check(monitor.getMode()==AudioManager.MODE_NORMAL&&monitor.isBluetoothA2dpOn()&&monitor.getStreamVolume(AudioManager.STREAM_MUSIC)==level,"Ses veya bağlantı değişti.");
   check(r.read(data,0,N,AudioRecord.READ_BLOCKING)==N,"Mikrofon okunamadı.");
   if(i>=2){
    AudioDeviceInfo in=r.getRoutedDevice();
    check(in!=null&&in.getType()==AudioDeviceInfo.TYPE_BUILTIN_MIC,"Telefon mikrofonu kullanılamıyor.");
    if(t!=null){
     AudioDeviceInfo out=t.getRoutedDevice();
     check(out!=null&&out.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,"Test sesi Bluetooth üzerinden çalınamadı.");
    }
   }
   spectrum(data);
  }return q;
 }
 public void run(){
  AudioRecord rec=null;AudioTrack track=null;
  String result="eqFail('Ölçüm tamamlanamadı.')";
  try{
   AudioManager am=m.getSystemService(AudioManager.class);
   monitor=am;level=am.getStreamVolume(AudioManager.STREAM_MUSIC);check(!am.isMusicActive(),"Önce müziği duraklat.");
   AudioDeviceInfo speaker=null,mic=null;
   for(AudioDeviceInfo a:am.getDevices(AudioManager.GET_DEVICES_OUTPUTS))if(a.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP){check(speaker==null,"Diğer Bluetooth ses cihazlarını ayır.");speaker=a;}
   for(AudioDeviceInfo a:am.getDevices(AudioManager.GET_DEVICES_INPUTS))if(a.getType()==AudioDeviceInfo.TYPE_BUILTIN_MIC){mic=a;break;}
   check(speaker!=null&&mic!=null,"Telefon mikrofonunu ve Bluetooth medya bağlantısını kontrol et.");
   short[] pcm=tone();
   boolean high=level*10>=am.getStreamMaxVolume(3)*8;
   if(high)for(int i=0;i<pcm.length;i++)pcm[i]=(short)(pcm[i]/4);
   AudioFormat fmt=new AudioFormat.Builder().setSampleRate(R).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
   track=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAudioFormat(fmt).setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.length*2).build();
   check(track.setPreferredDevice(speaker)&&track.write(pcm,0,pcm.length)==pcm.length,"Bluetooth çıkışı hazır değil.");
   int source="true".equals(am.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED))?MediaRecorder.AudioSource.UNPROCESSED:MediaRecorder.AudioSource.VOICE_RECOGNITION;
   rec=new AudioRecord(source,R,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(4*N,2*AudioRecord.getMinBufferSize(R,16,2)));
   check(rec.getState()==1&&rec.setPreferredDevice(mic),"Mikrofon kullanılamıyor.");
   progress("Ortam gürültüsü ölçülüyor…");rec.startRecording();
   short[][] noise=sample(rec,scan?12:20,null);
   check(!cancel&&!am.isMusicActive(),"Müzik çalmaya başladı.");
   progress("Test sesi çalıyor…");track.play();sample(rec,10,track);
   short[][] a=sample(rec,scan||high?12:20,track),b=sample(rec,scan||high?12:20,track);
   track.pause();
   result=scan?"volumeSample("+levelDb(coherent(noise),coherent(a),coherent(b))+")":"eqResult("+estimateFrames(noise,a,b)+")";
  }catch(IllegalArgumentException e){result="eqFail("+JSONObject.quote(e.getMessage())+")";}
   catch(Exception ignored){}
  finally{
   if(track!=null){try{track.pause();}catch(Exception ignored){}track.release();}
   if(rec!=null)rec.release();
   final String line=result;m.h.post(()->{if(m.job==this){m.job=null;if(!cancel)m.js(line);}});
  }
 }
}
