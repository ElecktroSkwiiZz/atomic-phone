package com.jbatomic.phone;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.AttributionSource;
import android.media.*;
import android.os.Binder;
import android.os.Build;
import android.os.Process;
import java.util.concurrent.*;

/** Only accepts PCM from the owning app. No filesystem, microphone, shell commands or network. */
@android.annotation.TargetApi(33)
public final class UplinkService extends IUplink.Stub {
    private final Context context;
    private final int owner;
    private AudioTrack track;
    private int token, frameBytes, sampleRate, channelCount;
    private boolean recreated,direct;
    private int telephonyDeviceId=-1;
    private long written, lastWrite;
    private final ScheduledExecutorService watchdog=Executors.newSingleThreadScheduledExecutor();
    public UplinkService(Context context){
        this.context=context;
        owner=context.getApplicationInfo().uid;
        watchdog.scheduleWithFixedDelay(()->{
            synchronized(this){
                if(track!=null&&(android.os.SystemClock.elapsedRealtime()-lastWrite>3000||!active()||(direct&&!routeConfirmed())))release();
            }
        },500,500,TimeUnit.MILLISECONDS);
    }
    private void authorize(){if(Binder.getCallingUid()!=owner)throw new SecurityException("Invalid caller");}
    private AudioManager manager(){return context.getSystemService(AudioManager.class);}
    private boolean active(){try{return manager().getMode()==AudioManager.MODE_IN_CALL;}catch(RuntimeException e){return false;}}
    private boolean routeConfirmed(){try{AudioDeviceInfo d=track==null?null:track.getRoutedDevice();return d!=null&&d.getType()==AudioDeviceInfo.TYPE_TELEPHONY&&d.getId()==telephonyDeviceId;}catch(RuntimeException e){return false;}}
    private void release(){AudioTrack old=track;track=null;if(old!=null){try{old.pause();old.flush();}catch(RuntimeException ignored){}try{old.release();}catch(RuntimeException ignored){}}}
    private Context attributedContext() throws Exception {
        if(Process.myUid()!=2000)return context;
        Context shell=context.createPackageContext("com.android.shell",0);
        return new ContextWrapper(shell){
            @Override public String getPackageName(){return "com.android.shell";}
            @Override public AttributionSource getAttributionSource(){return new AttributionSource.Builder(2000).setPackageName("com.android.shell").build();}
        };
    }
    @Override public synchronized void open(int id,int rate,int channels,boolean direct){
        authorize();
        long identity=Binder.clearCallingIdentity();
        try{
            createTrack(id,rate,channels,direct);
        }finally{Binder.restoreCallingIdentity(identity);}
    }
    private void createTrack(int id,int rate,int channels,boolean useDirect){
        try{
            release();
            if(Build.VERSION.SDK_INT<33||!active())throw new IllegalStateException("Android 13+ active cellular call required");
            if(Process.myUid()!=0&&Process.myUid()!=2000)throw new SecurityException("Root or shell required");
            if(rate<8000||rate>48000||(channels!=1&&channels!=2))throw new IllegalArgumentException("Unsupported PCM format");
            AudioManager audio=manager();
            direct=useDirect;telephonyDeviceId=-1;
            AudioAttributes.Builder attrs=new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH);
            AudioDeviceInfo tx=null;
            if(direct){
                for(AudioDeviceInfo d:audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)){
                    if(d.getType()==AudioDeviceInfo.TYPE_TELEPHONY){tx=d;break;}
                }
                if(tx==null)throw new UnsupportedOperationException("TYPE_TELEPHONY output unavailable");
                attrs.setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION);
            }else{
                if(!Boolean.TRUE.equals(AudioManager.class.getMethod("isPstnCallAudioInterceptable").invoke(audio)))throw new UnsupportedOperationException("PSTN audio not accessible");
                AudioAttributes.Builder.class.getMethod("setSystemUsage",int.class).invoke(attrs,17);
            }
            int channelMask=channels==1?AudioFormat.CHANNEL_OUT_MONO:AudioFormat.CHANNEL_OUT_STEREO;
            AudioFormat format=new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(channelMask).build();
            AudioTrack.Builder builder=new AudioTrack.Builder().setAudioAttributes(attrs.build()).setAudioFormat(format).setTransferMode(AudioTrack.MODE_STREAM);
            AudioTrack.Builder.class.getMethod("setContext",Context.class).invoke(builder,attributedContext());
            if(direct){
                int min=AudioTrack.getMinBufferSize(rate,channelMask,AudioFormat.ENCODING_PCM_16BIT);
                if(min<=0)throw new IllegalStateException("Unsupported direct audio buffer at "+rate+" Hz");
                builder.setBufferSizeInBytes(Math.max(min,rate*channels*2/5));
            }else AudioTrack.Builder.class.getMethod("setCallRedirectionMode",int.class).invoke(builder,1);
            track=builder.build();
            if(track.getState()!=AudioTrack.STATE_INITIALIZED)throw new IllegalStateException("Uplink initialization failed");
            token=id;frameBytes=channels*2;sampleRate=rate;channelCount=channels;written=0;recreated=false;
            if(direct){
                if(!track.setPreferredDevice(tx))throw new IllegalStateException("Telephony route request refused");
                telephonyDeviceId=tx.getId();
                // Only silence is submitted until Android confirms the actual modem route.
                byte[] silence=new byte[rate*frameBytes/25];
                int n=track.write(silence,0,silence.length,AudioTrack.WRITE_NON_BLOCKING);
                if(n<0)throw new IllegalStateException("Direct prefill error "+n);
                written=n/frameBytes;
            }
            track.play();
            if(direct){
                long deadline=android.os.SystemClock.elapsedRealtime()+500;
                while(!routeConfirmed()&&active()&&android.os.SystemClock.elapsedRealtime()<deadline){
                    Thread.sleep(20);
                }
                if(!active()||!routeConfirmed())throw new IllegalStateException("TYPE_TELEPHONY route not confirmed; no sound sent");
            }
            lastWrite=android.os.SystemClock.elapsedRealtime();
            android.util.Log.i("AtomicSoundboard",(direct?"Direct telephony":"Call redirection")+" ready at "+rate+" Hz");
        }catch(Exception e){
            release();Throwable cause=e instanceof java.lang.reflect.InvocationTargetException&&e.getCause()!=null?e.getCause():e;
            throw new IllegalStateException(cause.getClass().getSimpleName()+": "+cause.getMessage());
        }
    }
    @Override public synchronized int push(int id,byte[] pcm){
        authorize();
        long identity=Binder.clearCallingIdentity();
        try{
            if(track==null||id!=token)throw new IllegalStateException("No active uplink");
            if(!active()){release();throw new IllegalStateException("Call ended");}
            if(pcm==null||pcm.length>32768||pcm.length%frameBytes!=0)throw new IllegalArgumentException("Invalid PCM block");
            if(direct&&!routeConfirmed()){release();throw new IllegalStateException("Telephony route lost; playback stopped");}
            int n=track.write(pcm,0,pcm.length,AudioTrack.WRITE_NON_BLOCKING);
            if(n==AudioTrack.ERROR_DEAD_OBJECT&&!direct&&written==0&&!recreated){
                int rate=sampleRate,channels=channelCount;
                release();
                // Recreate once before any accepted samples; never replay an already transmitted sound.
                createTrack(id,rate,channels,false);
                recreated=true;
                n=track.write(pcm,0,pcm.length,AudioTrack.WRITE_NON_BLOCKING);
            }
            if(n<0){
                release();
                throw new IllegalStateException(n==AudioTrack.ERROR_DEAD_OBJECT
                    ?"ERROR_DEAD_OBJECT (-6): uplink invalidated; device audio policy/HAL may reject injection"
                    :"AudioTrack write error "+n);
            }
            written+=n/frameBytes;lastWrite=android.os.SystemClock.elapsedRealtime();return n;
        }finally{Binder.restoreCallingIdentity(identity);}
    }
    @Override public synchronized long pending(int id){
        authorize();if(track==null||id!=token||!active())throw new IllegalStateException("Uplink closed");
        if(direct&&!routeConfirmed()){release();throw new IllegalStateException("Telephony route lost; playback stopped");}
        lastWrite=android.os.SystemClock.elapsedRealtime();
        return Math.max(0,written-Integer.toUnsignedLong(track.getPlaybackHeadPosition()));
    }
    @Override public synchronized void stop(int id){authorize();if(token==id)release();}
    @Override public synchronized void destroy(){
        int caller=Binder.getCallingUid();
        if(caller!=owner&&caller!=0&&caller!=2000&&caller!=1000)throw new SecurityException("Invalid caller");
        release();watchdog.shutdownNow();System.exit(0);
    }
}
