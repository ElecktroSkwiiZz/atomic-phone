package com.jbatomic.phone;
import android.app.Activity;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.*;
import java.io.File;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import rikka.shizuku.Shizuku;

/** Foreground consent-bound capture. The app alone writes to its private directory. */
final class PrivilegedRecorder {
    interface Result{void finished(boolean saved,String error);}
    private static final AtomicInteger TOKENS=new AtomicInteger();
    private final Activity a;
    private Session session;
    PrivilegedRecorder(Activity a){this.a=a;}
    static boolean ready(){return PrivilegedSound.ready();}
    boolean running(){return session!=null&&!session.stopped;}
    boolean busy(){return session!=null;}
    boolean start(boolean remoteOnly,Result result){
        if(busy()||!ready())return false;
        Session s=new Session(remoteOnly,result);session=s;
        try{s.bound=true;Shizuku.bindUserService(s.args,s.connection);s.handler.postDelayed(()->{if(!s.started)s.finish(false,"Shizuku connection timeout");},8000);return true;}
        catch(RuntimeException e){s.finish(false,e.getClass().getSimpleName());return false;}
    }
    void stop(){Session s=session;if(s!=null){s.stopped=true;if(!s.started)s.finish(false,"");}}
    private final class Session{
        final Handler handler=new Handler(Looper.getMainLooper());
        final ExecutorService worker=Executors.newSingleThreadExecutor();
        final int token=TOKENS.incrementAndGet();
        final Result result;
        final boolean remoteOnly;
        final Shizuku.UserServiceArgs args=new Shizuku.UserServiceArgs(new ComponentName(a,CallCaptureService.class)).processNameSuffix("callcapture").daemon(false).version(20).tag("atomic-callcapture");
        volatile boolean stopped;
        boolean bound,started,finished;
        final ServiceConnection connection=new ServiceConnection(){
            @Override public void onServiceConnected(ComponentName name,IBinder binder){
                if(finished||stopped||started)return;
                started=true;ICallCapture remote=ICallCapture.Stub.asInterface(binder);
                worker.execute(()->capture(remote));
            }
            @Override public void onServiceDisconnected(ComponentName name){stopped=true;if(!started)finish(false,"Shizuku service disconnected");}
        };
        Session(boolean remoteOnly,Result r){this.remoteOnly=remoteOnly;result=r;}
        void capture(ICallCapture remote){
            File part=null,target=null;boolean saved=false;String error="";
            try{
                if(stopped)return;
                File dir=Recorder.directory(a);if(!dir.isDirectory()&&!dir.mkdirs())throw new java.io.IOException("Storage unavailable");
                String name=System.currentTimeMillis()+"-"+UUID.randomUUID()+(remoteOnly?"-remote":"-both");
                part=new File(dir,name+".part");target=new File(dir,name+".wav");
                if(stopped)return;
                int rate=remote.open(token,remoteOnly);
                if(stopped)return;
                boolean useful;
                try(CaptureWav wav=new CaptureWav(part,rate)){
                    long began=SystemClock.elapsedRealtime(),last=began;
                    while(!stopped){
                        if(SystemClock.elapsedRealtime()-began>=3600000L){error="Recording limit (60 min)";break;}
                        byte[] pcm=remote.pull(token);
                        if(stopped)break;
                        if(pcm.length>0){wav.append(pcm);last=SystemClock.elapsedRealtime();}
                        else{if(SystemClock.elapsedRealtime()-last>3000)throw new IllegalStateException("No PCM received");Thread.sleep(20);}
                    }
                    useful=wav.useful();
                }
                if(useful){if(!part.renameTo(target))throw new java.io.IOException("Could not save WAV");saved=true;}
                else if(!error.isEmpty()||!stopped)error="Empty or silent capture";
                else error="Empty or silent capture";
            }catch(Exception e){error=e.getClass().getSimpleName()+": "+String.valueOf(e.getMessage());android.util.Log.w("AtomicRecorder","Capture failed",e);}
            finally{
                try{remote.stop(token);}catch(Exception ignored){}
                if(part!=null&&part.exists())part.delete();
                final boolean ok=saved;final String why=error;
                handler.post(()->finish(ok,why));
            }
        }
        void finish(boolean saved,String error){
            if(finished)return;finished=true;stopped=true;handler.removeCallbacksAndMessages(null);worker.shutdown();
            if(bound)try{Shizuku.unbindUserService(args,connection,true);}catch(RuntimeException ignored){}
            bound=false;if(session==this)session=null;
            result.finished(saved,error);
        }
    }
}
