package com.jbatomic.phone;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.AttributionSource;
import android.content.pm.PackageManager;
import android.media.*;
import android.os.*;
import java.util.concurrent.*;

/** Dedicated Shizuku capture service. No files, network, microphone fallback or audio routing changes. */
@android.annotation.TargetApi(33)
public final class CallCaptureService extends ICallCapture.Stub {
    private final Context context;
    private final int owner;
    private final ScheduledExecutorService watchdog=Executors.newSingleThreadScheduledExecutor();
    private AudioRecord record;
    private int token, rate;
    private long touched;
    public CallCaptureService(Context context){
        this.context=context;owner=context.getApplicationInfo().uid;
        watchdog.scheduleWithFixedDelay(()->{
            synchronized(this){if(record!=null&&(!active()||SystemClock.elapsedRealtime()-touched>1200))release();}
        },200,200,TimeUnit.MILLISECONDS);
    }
    private void authorize(){if(Binder.getCallingUid()!=owner)throw new SecurityException("Invalid caller");}
    private boolean active(){try{return context.getSystemService(AudioManager.class).getMode()==AudioManager.MODE_IN_CALL;}catch(RuntimeException e){return false;}}
    private void release(){AudioRecord r=record;record=null;if(r!=null){try{r.stop();}catch(RuntimeException ignored){}try{r.release();}catch(RuntimeException ignored){}}}
    private Context attributedContext()throws Exception{
        if(android.os.Process.myUid()!=2000)return context;
        Context shell=context.createPackageContext("com.android.shell",0);
        return new ContextWrapper(shell){
            @Override public String getPackageName(){return "com.android.shell";}
            @Override public AttributionSource getAttributionSource(){return new AttributionSource.Builder(2000).setPackageName("com.android.shell").build();}
        };
    }
    @Override public synchronized int open(int id,boolean remoteOnly){
        authorize();long identity=Binder.clearCallingIdentity();
        try{
            release();
            if(!active()||Build.VERSION.SDK_INT<33)throw new IllegalStateException("Active cellular call and Android 13+ required");
            int uid=android.os.Process.myUid();
            if(uid!=0&&uid!=2000)throw new SecurityException("Root or shell required");
            if(uid!=0&&context.checkPermission("android.permission.CAPTURE_AUDIO_OUTPUT",android.os.Process.myPid(),uid)!=PackageManager.PERMISSION_GRANTED)
                throw new SecurityException("Shell lacks CAPTURE_AUDIO_OUTPUT");
            final int source=remoteOnly?MediaRecorder.AudioSource.VOICE_DOWNLINK:MediaRecorder.AudioSource.VOICE_CALL;
            final String sourceName=remoteOnly?"VOICE_DOWNLINK":"VOICE_CALL";
            String error="";
            for(int hz:new int[]{16000,8000,48000}){
                if(!active())break;
                try{
                    int min=AudioRecord.getMinBufferSize(hz,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
                    if(min<=0)throw new IllegalStateException("Unsupported buffer");
                    AudioFormat format=new AudioFormat.Builder().setSampleRate(hz).setChannelMask(AudioFormat.CHANNEL_IN_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build();
                    // Permission belongs to the shell/root process, never to the ordinary APK.
                    AudioRecord.Builder b=new AudioRecord.Builder().setAudioSource(source).setAudioFormat(format).setBufferSizeInBytes(Math.max(min,hz));
                    AudioRecord.Builder.class.getMethod("setContext",Context.class).invoke(b,attributedContext());
                    record=b.build();
                    if(record.getState()!=AudioRecord.STATE_INITIALIZED||record.getAudioSource()!=source)throw new IllegalStateException(sourceName+" source unavailable");
                    if(!active())throw new IllegalStateException("Call ended");
                    record.startRecording();
                    if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IllegalStateException("Capture did not start");
                    token=id;rate=hz;touched=SystemClock.elapsedRealtime();return rate;
                }catch(Exception e){release();Throwable cause=e instanceof java.lang.reflect.InvocationTargetException&&e.getCause()!=null?e.getCause():e;error=hz+" Hz: "+cause.getClass().getSimpleName()+": "+cause.getMessage();}
            }
            throw new IllegalStateException(sourceName+" refused: "+error);
        }finally{Binder.restoreCallingIdentity(identity);}
    }
    @Override public synchronized byte[] pull(int id){
        authorize();long identity=Binder.clearCallingIdentity();
        try{
            if(record==null||id!=token)throw new IllegalStateException("Capture closed");
            if(!active()||SystemClock.elapsedRealtime()-touched>1200){release();throw new IllegalStateException("Call ended or capture lease expired");}
            byte[] data=new byte[rate*2/10];
            int n=record.read(data,0,data.length,AudioRecord.READ_NON_BLOCKING);
            if(n<0){release();throw new IllegalStateException("AudioRecord read error "+n);}
            if((n&1)!=0){release();throw new IllegalStateException("Unaligned PCM");}
            touched=SystemClock.elapsedRealtime();
            return java.util.Arrays.copyOf(data,n);
        }finally{Binder.restoreCallingIdentity(identity);}
    }
    @Override public synchronized void stop(int id){authorize();if(token==id)release();}
    @Override public synchronized void destroy(){
        int uid=Binder.getCallingUid();
        if(uid!=owner&&uid!=0&&uid!=2000&&uid!=1000)throw new SecurityException("Invalid caller");
        release();watchdog.shutdownNow();System.exit(0);
    }
}
