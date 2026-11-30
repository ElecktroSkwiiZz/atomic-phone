package com.jbatomic.phone;
import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import java.io.File;
import java.util.UUID;

/** Foreground-only, explicitly consented recording on devices granting the privileged capture permission. */
final class Recorder {
    private MediaRecorder media;
    private File temporary, completed;
    static boolean supported(Context c){return c.checkSelfPermission("android.permission.CAPTURE_AUDIO_OUTPUT")==PackageManager.PERMISSION_GRANTED;}
    static File directory(Context c){return new File(c.getFilesDir(),"recordings");}
    boolean running(){return media!=null;}
    boolean start(Context c,Runnable failed){
        if(running()||!supported(c)||c.checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)return false;
        File dir=directory(c);if(!dir.exists()&&!dir.mkdirs())return false;
        String id=System.currentTimeMillis()+"-"+UUID.randomUUID();
        temporary=new File(dir,id+".part");completed=new File(dir,id+".m4a");
        try{
            media=new MediaRecorder();
            media.setAudioSource(MediaRecorder.AudioSource.VOICE_CALL);
            media.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            media.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            media.setOutputFile(temporary.getAbsolutePath());
            media.setOnErrorListener((mr,what,extra)->{if(media==mr){discard();failed.run();}});
            media.prepare();media.start();return true;
        }catch(Exception e){discard();return false;}
    }
    boolean stop(){
        if(media==null)return false;
        boolean good=false;try{media.stop();good=true;}catch(RuntimeException ignored){}
        release();
        boolean saved=good&&temporary!=null&&temporary.length()>0&&temporary.renameTo(completed);
        if(!saved&&temporary!=null)temporary.delete();
        temporary=null;completed=null;return saved;
    }
    private void release(){if(media!=null){try{media.release();}catch(RuntimeException ignored){}media=null;}}
    private void discard(){release();if(temporary!=null)temporary.delete();temporary=null;completed=null;}
}