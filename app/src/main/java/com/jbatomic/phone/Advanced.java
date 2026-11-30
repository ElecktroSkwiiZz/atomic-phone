package com.jbatomic.phone;
import android.content.Context;
import android.content.SharedPreferences;
import android.app.Activity;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.widget.LinearLayout;

/** Optional local audio effects. Never writes to Telecom's uplink or changes routing. */
final class Advanced {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("advanced",0);}
    static boolean soundboard(Context c){return prefs(c).getBoolean("soundboard",false);}
    static boolean directory(Context c){return prefs(c).getBoolean("directory",true);}
    static boolean suggestions(Context c){return prefs(c).getBoolean("suggestions",true);}
    static String lookup(Context c,String raw){return directory(c)?PublicNumbers.lookup(raw):null;}
    static android.app.Dialog showSounds(Activity a){
        CallDesign.Sheet s=new CallDesign.Sheet(a,Ui.t("Soundboard","Soundboard"),Ui.t("Sons locaux uniquement. Transmission à l’interlocuteur non garantie.","Local playback only. Remote party may not hear it."));
        final ToneGenerator[] tone={null};
        String[] names={Ui.t("Bip court","Short beep"),Ui.t("Double bip","Double beep"),Ui.t("Confirmation","Confirmation"),Ui.t("Signal bref","Short signal")};
        int[] sounds={ToneGenerator.TONE_PROP_BEEP,ToneGenerator.TONE_PROP_BEEP2,ToneGenerator.TONE_PROP_ACK,ToneGenerator.TONE_PROP_PROMPT};
        for(int i=0;i<names.length;i++){final int index=i;CallDesign.primary(a,s.body,CallDesign.SPEAKER,names[i],Ui.PANEL,()->{
            try{if(tone[0]==null)tone[0]=new ToneGenerator(AudioManager.STREAM_MUSIC,35);tone[0].stopTone();tone[0].startTone(sounds[index],220);}catch(RuntimeException e){Ui.toast(a,Ui.t("Lecture indisponible","Playback unavailable"));}
        });}
        s.dialog.setOnDismissListener(d->{if(tone[0]!=null){tone[0].stopTone();tone[0].release();tone[0]=null;}});
        s.show(a);return s.dialog;
    }
}
