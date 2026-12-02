package com.jbatomic.phone;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.widget.TextView;
import java.io.*;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;

/** Private sound library; local preview outside calls, privileged injection inside calls. */
final class Advanced {
    private static final long MAX_BYTES=20L*1024*1024;
    private static final int MAX_FILES=40;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("advanced",0);}
    static boolean soundboard(Context c){return prefs(c).getBoolean("soundboard",false);}
    static boolean directory(Context c){return prefs(c).getBoolean("directory",true);}
    static boolean suggestions(Context c){return prefs(c).getBoolean("suggestions",true);}
    static String lookup(Context c,String raw){return directory(c)?PublicNumbers.lookup(raw):null;}
    static String t(String f,String e){return Ui.t(f,e);}
    static File soundDir(Context c){return new File(c.getFilesDir(),"soundboard");}
    static File[] sounds(Context c){
        File[] files=soundDir(c).listFiles(f->f.isFile()&&!f.getName().endsWith(".part")&&f.getName().length()>37);
        if(files==null)return new File[0];
        Arrays.sort(files,Comparator.comparing(Advanced::name,String.CASE_INSENSITIVE_ORDER));
        return files;
    }
    static String name(File f){return f.getName().substring(37);}
    static synchronized void importAudio(Context c,Uri uri) throws IOException {
        if(sounds(c).length>=MAX_FILES)throw new IOException(t("Limite de 40 sons atteinte","40-sound limit reached"));
        File dir=soundDir(c);
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException(t("Stockage indisponible","Storage unavailable"));
        String label="audio";
        try(Cursor cursor=c.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(cursor!=null&&cursor.moveToFirst()&&!cursor.isNull(0))label=cursor.getString(0);
        }catch(RuntimeException ignored){}
        label=label.replaceAll("[/\\\\\\p{Cntrl}]","_").trim();
        if(label.isEmpty())label="audio";
        if(label.length()>80)label=label.substring(0,80);
        if(label.endsWith(".part"))label+=".audio";
        String id=UUID.randomUUID().toString()+"_";
        File target=new File(dir,id+label),temp=new File(dir,id+".part");
        try{
            try(InputStream in=c.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
                if(in==null)throw new IOException(t("Fichier inaccessible","File unavailable"));
                byte[] buffer=new byte[32768];long total=0;int n;
                while((n=in.read(buffer))!=-1){
                    total+=n;if(total>MAX_BYTES)throw new IOException(t("Fichier trop volumineux (20 Mo maximum)","File too large (20 MB maximum)"));
                    out.write(buffer,0,n);
                }
                if(total==0)throw new IOException(t("Fichier vide","Empty file"));
            }
            MediaMetadataRetriever probe=new MediaMetadataRetriever();
            try{
                probe.setDataSource(temp.getAbsolutePath());
                if(!"yes".equals(probe.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)))
                    throw new IOException(t("Aucune piste audio détectée","No audio track detected"));
            }catch(RuntimeException e){throw new IOException(t("Format audio non reconnu","Unsupported audio format"),e);}
            finally{try{probe.release();}catch(Exception ignored){}}
            if(!temp.renameTo(target))throw new IOException(t("Enregistrement du fichier impossible","Unable to save file"));
        }finally{if(temp.exists()&&!temp.delete())android.util.Log.w("AtomicSoundboard","Temporary file cleanup failed");}
    }
    static android.app.Dialog showSounds(Activity a,boolean inCall){
        CallDesign.Sheet s=new CallDesign.Sheet(a,"Soundboard",inCall?t("Injection expérimentale • un nouveau son remplace le précédent. Confirmez que votre interlocuteur entend le son.","Experimental injection • a new sound replaces the previous one. Confirm the recipient can hear the sound."):t("Préécoute hors appel • ne transmet aucun son.","Outside-call preview • no transmission."));
        TextView status=Ui.label(a,s.body,t("Choisissez un son","Choose a sound"),13);
        final Playback playback=new Playback(a,status);
        final PrivilegedSound.Session injection=inCall?new PrivilegedSound.Session(a,status):null;
        if(inCall){
            status.setText(PrivilegedSound.MODES[injection.mode]+" • "+PrivilegedSound.status());
            status.setTextIsSelectable(true);
            CallDesign.primary(a,s.body,CallDesign.SLIDERS,t("Moteur / fréquence","Engine / sample rate"),Ui.PANEL,()->{
                injection.stop();
                new android.app.AlertDialog.Builder(a).setTitle(t("Moteur audio privilégié","Privileged audio engine"))
                    .setSingleChoiceItems(PrivilegedSound.MODES,injection.mode,(d,w)->{injection.setMode(w);d.dismiss();})
                    .setNegativeButton(t("Annuler","Cancel"),null).show();
            });
            Ui.button(a,s.body,t("Copier le diagnostic","Copy diagnostic"),()->{
                String report=android.os.Build.MANUFACTURER+" "+android.os.Build.MODEL+" • Android "+android.os.Build.VERSION.RELEASE+"\n"+status.getText()+"\n"+injection.diagnostic();
                a.getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("Soundboard",report));
                Ui.toast(a,t("Diagnostic copié","Diagnostic copied"));
            });
        }
        String[] names={t("Bip court","Short beep"),t("Double bip","Double beep"),t("Confirmation","Confirmation"),t("Signal bref","Short signal")};
        for(int i=0;i<names.length;i++){
            final int index=i;
            CallDesign.primary(a,s.body,CallDesign.MUSIC,names[i],Ui.PANEL,()->{
                try{File wav=new File(a.getCacheDir(),"atomic_effect_v1_"+index+".wav");if(!wav.isFile()||wav.length()<44){try(OutputStream out=new FileOutputStream(wav)){out.write(SoundWave.effect(index));}}if(inCall)injection.play(wav,names[index]);else playback.play(wav,names[index]);}
                catch(Exception e){if(inCall)status.setText(t("Impossible de préparer le son","Could not prepare sound"));else playback.fail();}
            });
        }
        File[] files=sounds(a);
        if(files.length>0){
            Ui.caption(a,s.body,t("MES SONS","MY SOUNDS"));
            for(File f:files)CallDesign.primary(a,s.body,CallDesign.MUSIC,name(f),Ui.PANEL,()->{if(inCall)injection.play(f,name(f));else playback.play(f,name(f));});
        }
        CallDesign.primary(a,s.body,CallDesign.STOP,t("Arrêter","Stop"),Ui.PANEL,()->{if(inCall)injection.stop();else playback.stop();status.setText(t("Lecture arrêtée","Playback stopped"));});
        s.dialog.setOnDismissListener(d->{playback.stop();if(injection!=null)injection.close();});
        s.show(a);
        if(!(a instanceof CallActivity))s.dialog.setVolumeControlStream(AudioManager.STREAM_MUSIC);
        return s.dialog;
    }
    private static final class Playback {
        final Activity activity;
        final TextView status;
        MediaPlayer player;
        Playback(Activity a,TextView status){this.activity=a;this.status=status;}
        void stop(){
            MediaPlayer old=player;player=null;
            if(old!=null)try{old.release();}catch(RuntimeException ignored){}
        }
        void fail(){stop();status.setText(t("Lecture impossible : vérifiez le format et la sortie audio.","Playback failed: check format and audio output."));Ui.toast(activity,status.getText().toString());}
        void play(File file,String title){
            stop();
            AudioManager audio=activity.getSystemService(AudioManager.class);
            if(audio!=null&&audio.getStreamVolume(AudioManager.STREAM_MUSIC)==0){
                status.setText(t("Volume multimédia à zéro : augmentez-le.","Media volume is zero: turn it up."));Ui.toast(activity,status.getText().toString());return;
            }
            status.setText(t("Chargement : ","Loading: ")+title);
            try{
                MediaPlayer mp=new MediaPlayer();player=mp;
                mp.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
                mp.setDataSource(file.getAbsolutePath());
                mp.setVolume(1f,1f);
                mp.setOnPreparedListener(p->{if(player==p){try{p.start();status.setText(t("Lecture : ","Playing: ")+title);}catch(RuntimeException e){fail();}}});
                mp.setOnCompletionListener(p->{if(player==p){stop();status.setText(t("Lecture terminée","Playback finished"));}});
                mp.setOnErrorListener((p,what,extra)->{if(player==p)fail();return true;});
                mp.prepareAsync();
            }catch(Exception e){android.util.Log.w("AtomicSoundboard","Playback failed",e);fail();}
        }
    }
}
