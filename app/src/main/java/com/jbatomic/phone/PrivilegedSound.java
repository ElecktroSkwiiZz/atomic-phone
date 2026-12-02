package com.jbatomic.phone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.*;
import android.widget.TextView;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import rikka.shizuku.Shizuku;

/** Shizuku shell or root/Sui only. No local fallback during calls. */
final class PrivilegedSound {
    static String t(String f,String e){return Ui.t(f,e);}
    static boolean ready(){
        try{return Build.VERSION.SDK_INT>=33&&Shizuku.pingBinder()&&Shizuku.getVersion()>=13&&Shizuku.checkSelfPermission()==PackageManager.PERMISSION_GRANTED&&(Shizuku.getUid()==0||Shizuku.getUid()==2000);}
        catch(RuntimeException e){return false;}
    }
    static String status(){
        if(Build.VERSION.SDK_INT<33)return t("Android 13 minimum","Android 13 minimum");
        try{
            if(!Shizuku.pingBinder())return t("Shizuku / Sui non démarré","Shizuku / Sui not running");
            if(Shizuku.getVersion()<13)return t("Shizuku 13+ requis","Shizuku 13+ required");
            if(Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED)return t("Autorisation requise","Permission required");
            if(Shizuku.getUid()==0)return t("Root / Magisk (Sui ou Shizuku) • autorisé","Root / Magisk (Sui or Shizuku) • authorized");
            if(Shizuku.getUid()==2000)return t("Shizuku ADB • autorisé","Shizuku ADB • authorized");
        }catch(RuntimeException ignored){}
        return t("Moteur indisponible","Engine unavailable");
    }
    static void openManager(Activity a){
        try{
            android.content.Intent launch=a.getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api");
            if(launch!=null){a.startActivity(launch);return;}
        }catch(RuntimeException ignored){}
        new AlertDialog.Builder(a).setTitle("Shizuku")
            .setMessage(t("Ouvrez Shizuku depuis le lanceur ou consultez le guide officiel si l’application est absente.","Open Shizuku from the launcher or consult its official guide if not installed."))
            .setPositiveButton(t("Guide officiel","Official guide"),(d,w)->{try{a.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://shizuku.rikka.app/guide/setup/")));}catch(RuntimeException ignored){}})
            .setNegativeButton(t("Fermer","Close"),null).show();
    }
    static void setup(Activity a){
        if(Build.VERSION.SDK_INT>=33&&Shizuku.pingBinder()){
            try{
                if(Shizuku.getVersion()>=13&&Shizuku.checkSelfPermission()!=PackageManager.PERMISSION_GRANTED&&!Shizuku.shouldShowRequestPermissionRationale()){
                    Shizuku.requestPermission(903);return;
                }
            }catch(RuntimeException ignored){}
        }
        new AlertDialog.Builder(a).setTitle(t("Moteur audio privilégié","Privileged audio engine"))
            .setMessage(status()+"\n\n"+t("Sans root : démarrez Shizuku par débogage sans fil puis autorisez ATOMIC Phone.\nAvec root : démarrez Shizuku en root ou utilisez Sui (Magisk).\nLe son est injecté uniquement pendant un appel actif. Test réel requis.","Without root: start Shizuku using wireless debugging and authorize ATOMIC Phone.\nWith root: start Shizuku as root or use Sui (Magisk).\nSound is injected only in active calls. Real-world test required."))
            .setPositiveButton(t("Ouvrir Shizuku","Open Shizuku"),(d,w)->openManager(a)).setNegativeButton(t("Fermer","Close"),null).show();
    }
    static final String[] MODES={"Direct 16 kHz","Direct 8 kHz","Direct 48 kHz","PSTN 16 kHz"};
    private static final AtomicInteger TOKENS=new AtomicInteger();
    static final class Session {
        final Activity a;final TextView status;
        final Handler handler=new Handler(Looper.getMainLooper());
        final LatestSoundWorker worker=new LatestSoundWorker();
        final Shizuku.UserServiceArgs args;
        volatile IUplink remote;volatile int generation;volatile boolean closed;
        ServiceConnection connection;
        File queued;String title;int mode;
        long lastRelease; // Worker thread only.
        int requested,started,replaced,completed,failures;
        String lastError="";
        Session(Activity a,TextView status){
            this.a=a;this.status=status;
            mode=Math.max(0,Math.min(MODES.length-1,a.getSharedPreferences("sound_engine",0).getInt("mode",0)));
            args=new Shizuku.UserServiceArgs(new ComponentName(a,UplinkService.class)).processNameSuffix("uplink").daemon(false).version(18).tag("atomic-uplink");
        }
        void setMode(int index){stop();mode=index;a.getSharedPreferences("sound_engine",0).edit().putInt("mode",index).apply();status.setText(MODES[mode]+" • "+PrivilegedSound.status());}
        String diagnostic(){
            return "Requested="+requested+" • started="+started+" • replaced="+replaced+" • completed="+completed+" • failures="+failures
                +(lastError.isEmpty()?"":"\nLast error: "+lastError);
        }
        void disconnect(){
            ServiceConnection old=connection;connection=null;remote=null;
            if(old!=null)try{Shizuku.unbindUserService(args,old,true);}catch(RuntimeException ignored){}
        }
        void lost(ServiceConnection source){
            if(closed||source!=connection)return;
            stop();disconnect();status.setText(t("Service audio déconnecté • réessayez un son","Audio service disconnected • try a sound again"));
        }
        void connect(){
            if(connection!=null||closed)return;
            ServiceConnection attempt=new ServiceConnection(){
                @Override public void onServiceConnected(ComponentName n,IBinder b){
                    if(closed||connection!=this)return;
                    remote=IUplink.Stub.asInterface(b);
                    try{b.linkToDeath(()->handler.post(()->lost(this)),0);}catch(RemoteException e){lost(this);return;}
                    if(queued!=null)launch();
                }
                @Override public void onServiceDisconnected(ComponentName n){lost(this);}
                @Override public void onBindingDied(ComponentName n){lost(this);}
                @Override public void onNullBinding(ComponentName n){lost(this);}
            };
            connection=attempt;
            try{
                Shizuku.bindUserService(args,attempt);
                handler.postDelayed(()->{
                    if(!closed&&connection==attempt&&remote==null){
                        stop();disconnect();status.setText(t("Délai de connexion dépassé • réessayez","Connection timed out • try again"));
                    }
                },8000);
            }catch(RuntimeException e){stop();disconnect();status.setText(t("Connexion Shizuku impossible • réessayez","Shizuku connection failed • try again"));}
        }
        void play(File file,String name){
            if(closed)return;
            if(queued!=null||worker.busy())replaced++;
            stop();
            if(!ready()){status.setText(t("Moteur privilégié indisponible","Privileged engine unavailable"));return;}
            requested++;
            queued=file;title=name;
            status.setText(t("Préparation : ","Preparing: ")+name);
            if(remote!=null){launch();return;}
            // A second tap while binding replaces the pending sound, not the connection.
            connect();
        }
        void launch(){
            final File file=queued;final String name=title;final IUplink service=remote;final int id=generation;
            final boolean direct=mode!=3;final int rateOut=mode==1?8000:mode==2?48000:16000;final String engine=MODES[mode];
            queued=null;if(file==null||service==null||closed)return;
            worker.replace(()->{
                boolean[] opened={false};
                try{
                    check(id);
                    decode(file,new Sink(){
                        PcmTelephone pcmFormat;
                        public void open(int rate,int channels)throws Exception{
                            check(id);pcmFormat=new PcmTelephone(rate,channels,rateOut);
                            // Let the vendor audio HAL settle after the previous track was released.
                            long remaining=150-(SystemClock.elapsedRealtime()-lastRelease);
                            if(lastRelease!=0&&remaining>0)Thread.sleep(remaining);
                            check(id);opened[0]=true;service.open(id,rateOut,1,direct);check(id);
                            handler.post(()->{if(!closed)started++;});
                            update(id,engine+" • "+t("Injection en cours : ","Injecting: ")+name);
                        }
                        public void write(byte[] pcm)throws Exception{
                            pcm=pcmFormat.convert(pcm);
                            int offset=0;long stall=SystemClock.elapsedRealtime();
                            while(offset<pcm.length){
                                check(id);int size=Math.min(16384,pcm.length-offset);
                                int n=service.push(id,Arrays.copyOfRange(pcm,offset,offset+size));
                                if(n>0){offset+=n;stall=SystemClock.elapsedRealtime();}
                                else{if(SystemClock.elapsedRealtime()-stall>2500)throw new IllegalStateException("Audio output stalled");Thread.sleep(10);}
                            }
                        }
                    },()->check(id));
                    check(id);
                    long deadline=SystemClock.elapsedRealtime()+3000;
                    while(true){check(id);if(service.pending(id)<=0)break;if(SystemClock.elapsedRealtime()>deadline)throw new IllegalStateException("Audio drain timed out");Thread.sleep(20);}
                    handler.post(()->{if(!closed)completed++;});
                    update(id,t("Injection terminée • audibilité distante à confirmer","Injection finished • confirm remote audibility"));
                }catch(InterruptedException ignored){
                    // Replacement/stop is expected, not a playback error.
                }catch(Exception e){
                    if(!closed&&id==generation){
                        String error=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();
                        android.util.Log.w("AtomicSoundboard","Privileged injection failed",e);
                        handler.post(()->{if(!closed&&id==generation){failures++;lastError=error;}});
                        update(id,engine+" • "+t("Échec : ","Failed: ")+error+" • "+PrivilegedSound.status());
                    }
                }finally{
                    // Only the worker opens/stops tracks. Cleanup completes before any next request.
                    if(opened[0]){try{service.stop(id);}catch(Exception ignored){}lastRelease=SystemClock.elapsedRealtime();}
                }
            });
        }
        void check(int id)throws InterruptedException{if(closed||id!=generation||Thread.currentThread().isInterrupted())throw new InterruptedException();}
        void update(int id,String text){handler.post(()->{if(!closed&&id==generation)status.setText(text);});}
        void stop(){
            generation=TOKENS.incrementAndGet();queued=null;
            worker.clear();
            // The running task observes cancellation and releases its own token in finally.
        }
        void close(){
            stop();closed=true;handler.removeCallbacksAndMessages(null);worker.close();disconnect();
        }
    }
    interface Sink{void open(int rate,int channels)throws Exception;void write(byte[] pcm)throws Exception;}
    interface Cancel{void check()throws InterruptedException;}
    private static int val(MediaFormat f,String key,int fallback){return f.containsKey(key)?f.getInteger(key):fallback;}
    private static int frameSize(MediaFormat f)throws Exception{
        int channels=val(f,MediaFormat.KEY_CHANNEL_COUNT,0),rate=val(f,MediaFormat.KEY_SAMPLE_RATE,0);
        if((channels!=1&&channels!=2)||rate<8000||rate>48000||val(f,MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT)!=AudioFormat.ENCODING_PCM_16BIT)
            throw new IllegalArgumentException("PCM 16-bit mono/stereo 8–48 kHz required");
        return channels*2;
    }
    static void decode(File file,Sink sink,Cancel cancel)throws Exception{
        MediaExtractor extractor=new MediaExtractor();MediaCodec codec=null;
        long deadline=SystemClock.elapsedRealtime()+125000;
        try{
            extractor.setDataSource(file.getAbsolutePath());MediaFormat format=null;
            for(int i=0;i<extractor.getTrackCount();i++){
                MediaFormat f=extractor.getTrackFormat(i);String mime=f.getString(MediaFormat.KEY_MIME);
                if(mime!=null&&mime.startsWith("audio/")){format=f;extractor.selectTrack(i);break;}
            }
            if(format==null)throw new IllegalArgumentException("No audio track");
            if(format.containsKey(MediaFormat.KEY_DURATION)&&format.getLong(MediaFormat.KEY_DURATION)>120000000L)throw new IllegalArgumentException("Maximum 120 seconds per effect");
            String mime=format.getString(MediaFormat.KEY_MIME);
            if("audio/raw".equals(mime)){
                int frame=frameSize(format);sink.open(format.getInteger(MediaFormat.KEY_SAMPLE_RATE),format.getInteger(MediaFormat.KEY_CHANNEL_COUNT));
                ByteBuffer buf=ByteBuffer.allocate(262144);
                while(true){
                    cancel.check();if(SystemClock.elapsedRealtime()>deadline)throw new IllegalStateException("Playback timeout");
                    buf.clear();int n=extractor.readSampleData(buf,0);if(n<0)break;if(n%frame!=0||n>buf.capacity())throw new IllegalArgumentException("Invalid WAV sample");
                    if(n>0){byte[] pcm=new byte[n];buf.position(0);buf.get(pcm);sink.write(pcm);}extractor.advance();
                }return;
            }
            format.setInteger(MediaFormat.KEY_PCM_ENCODING,AudioFormat.ENCODING_PCM_16BIT);
            codec=MediaCodec.createDecoderByType(mime);codec.configure(format,null,null,0);codec.start();
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();boolean fed=false,done=false,opened=false;int frame=0;
            while(!done){
                cancel.check();if(SystemClock.elapsedRealtime()>deadline)throw new IllegalStateException("Playback timeout");
                if(!fed){
                    int in=codec.dequeueInputBuffer(10000);
                    if(in>=0){
                        ByteBuffer b=codec.getInputBuffer(in);if(b==null)throw new IllegalStateException("Decoder input missing");b.clear();int n=extractor.readSampleData(b,0);
                        if(n<0){codec.queueInputBuffer(in,0,0,0,MediaCodec.BUFFER_FLAG_END_OF_STREAM);fed=true;}
                        else{codec.queueInputBuffer(in,0,n,extractor.getSampleTime(),0);extractor.advance();}
                    }
                }
                int out=codec.dequeueOutputBuffer(info,10000);
                if(out==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    MediaFormat f=codec.getOutputFormat();if(opened)throw new IllegalArgumentException("Changing PCM format");
                    frame=frameSize(f);sink.open(f.getInteger(MediaFormat.KEY_SAMPLE_RATE),f.getInteger(MediaFormat.KEY_CHANNEL_COUNT));opened=true;
                }else if(out>=0){
                    try{
                        if(info.size>0&&(info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                            if(!opened){MediaFormat f=codec.getOutputFormat();frame=frameSize(f);sink.open(f.getInteger(MediaFormat.KEY_SAMPLE_RATE),f.getInteger(MediaFormat.KEY_CHANNEL_COUNT));opened=true;}
                            if(info.size%frame!=0)throw new IllegalArgumentException("Invalid PCM sample");
                            ByteBuffer b=codec.getOutputBuffer(out);if(b==null)throw new IllegalStateException("Decoder output missing");b.position(info.offset);b.limit(info.offset+info.size);byte[] pcm=new byte[info.size];b.get(pcm);sink.write(pcm);
                        }
                        done=(info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0;
                    }finally{codec.releaseOutputBuffer(out,false);}
                }
            }
            if(!opened)throw new IllegalArgumentException("Empty audio");
        }finally{if(codec!=null){try{codec.stop();}catch(RuntimeException ignored){}codec.release();}extractor.release();}
    }
}
