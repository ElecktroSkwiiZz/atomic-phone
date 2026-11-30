package com.jbatomic.phone;
import android.app.Activity;
import android.os.Bundle;
import android.telecom.*;
import android.widget.*;
import java.util.*;
public class CallActivity extends Activity {
    final Runnable listener=this::render;
    String t(String f,String e){return Ui.t(f,e);}
    @Override public void onCreate(Bundle b){super.onCreate(b);setShowWhenLocked(true);setTurnScreenOn(true);}
    @Override protected void onResume(){super.onResume();AtomicInCallService.uiChanged=listener;render();}
    @Override protected void onPause(){if(AtomicInCallService.uiChanged==listener)AtomicInCallService.uiChanged=null;super.onPause();}
    void render(){
        AtomicInCallService s=AtomicInCallService.instance;Call c=s==null?null:s.current();if(c==null){finish();return;}
        LinearLayout root=Ui.root(this);Ui.title(this,root,"ATOMIC Phone");boolean ring=c.getState()==Call.STATE_RINGING;
        Ui.label(this,root,ring?t("Appel entrant","Incoming call"):t("Appel en cours","Call in progress"),24);
        for(Call item:new ArrayList<>(s.calls)){
            if(item.getState()==Call.STATE_DISCONNECTED)continue;
            String n=item.getDetails().getHandle()==null?t("Numéro inconnu","Unknown number"):item.getDetails().getHandle().getSchemeSpecificPart();
            Ui.label(this,root,n,22);
            if(item.getState()==Call.STATE_RINGING){Ui.button(this,root,t("Répondre","Answer"),()->item.answer(VideoProfile.STATE_AUDIO_ONLY));Ui.button(this,root,t("Refuser","Decline"),()->item.reject(false,null));}
            else{if(item.getDetails().can(Call.Details.CAPABILITY_HOLD))Ui.button(this,root,item.getState()==Call.STATE_HOLDING?t("Reprendre","Resume"):t("Mettre en attente","Hold"),()->{if(item.getState()==Call.STATE_HOLDING)item.unhold();else item.hold();});Ui.button(this,root,t("Raccrocher","Hang up"),item::disconnect);}
        }
        if(!ring){CallAudioState audio=s.getCallAudioState();
            if(audio!=null){Ui.button(this,root,audio.isMuted()?t("Réactiver micro","Unmute"):t("Couper micro","Mute"),()->s.setMuted(!audio.isMuted()));
                if((audio.getSupportedRouteMask()&CallAudioState.ROUTE_SPEAKER)!=0)Ui.button(this,root,t("Haut-parleur","Speaker"),()->s.setAudioRoute(CallAudioState.ROUTE_SPEAKER));
                if((audio.getSupportedRouteMask()&CallAudioState.ROUTE_EARPIECE)!=0)Ui.button(this,root,t("Écouteur","Earpiece"),()->s.setAudioRoute(CallAudioState.ROUTE_EARPIECE));
                if((audio.getSupportedRouteMask()&CallAudioState.ROUTE_BLUETOOTH)!=0)Ui.button(this,root,"Bluetooth",()->s.setAudioRoute(CallAudioState.ROUTE_BLUETOOTH));}
            Ui.button(this,root,t("Clavier DTMF","DTMF keypad"),()->{String[] keys={"1","2","3","4","5","6","7","8","9","*","0","#"};new android.app.AlertDialog.Builder(this).setItems(keys,(d,i)->{c.playDtmfTone(keys[i].charAt(0));new android.os.Handler(getMainLooper()).postDelayed(c::stopDtmfTone,180);}).show();});
            Ui.label(this,root,t("REC indisponible dans cette version","REC unavailable in this build"),14);
        }
    }
}