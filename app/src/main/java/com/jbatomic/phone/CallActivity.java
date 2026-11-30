package com.jbatomic.phone;
import android.app.Activity;
import android.os.Bundle;
import android.os.SystemClock;
import android.telecom.*;
import android.view.Gravity;
import android.widget.*;
import java.util.*;
public class CallActivity extends Activity {
    final Runnable listener=this::render;
    String t(String f,String e){return Ui.t(f,e);}
    @Override public void onCreate(Bundle b){super.onCreate(b);setShowWhenLocked(true);setTurnScreenOn(true);}
    @Override protected void onResume(){super.onResume();AtomicInCallService.uiChanged=listener;render();}
    @Override protected void onPause(){if(AtomicInCallService.uiChanged==listener)AtomicInCallService.uiChanged=null;super.onPause();}
    String number(Call c){return c.getDetails().getHandle()==null?t("Numéro inconnu","Unknown number"):c.getDetails().getHandle().getSchemeSpecificPart();}
    String name(Call c){CharSequence n=c.getDetails().getCallerDisplayName();return n!=null&&n.length()>0?n.toString():number(c);}
    String state(Call c){switch(c.getState()){case Call.STATE_RINGING:return t("Appel entrant","Incoming call");case Call.STATE_ACTIVE:return t("Appel en cours","Connected");case Call.STATE_HOLDING:return t("En attente","On hold");case Call.STATE_DIALING:case Call.STATE_CONNECTING:return t("Connexion…","Connecting…");default:return t("Appel","Call");}}
    void render(){
        AtomicInCallService s=AtomicInCallService.instance;Call c=s==null?null:s.current();if(c==null){finish();return;}
        LinearLayout root=Ui.root(this);TextView brand=Ui.label(this,root,"ATOMIC Phone",15);Ui.center(brand);brand.setTextColor(Ui.BLUE);
        Ui.gap(this,root,18);TextView avatar=Ui.text(this,"☎",44,Ui.BLUE,true);Ui.center(avatar);avatar.setBackground(Ui.shape(this,Ui.PANEL,64));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(Ui.dp(this,96),Ui.dp(this,96));ap.gravity=Gravity.CENTER;root.addView(avatar,ap);
        Ui.gap(this,root,10);Ui.center(Ui.label(this,root,name(c),30));if(!name(c).equals(number(c)))Ui.center(Ui.label(this,root,number(c),16));Ui.center(Ui.label(this,root,state(c),16));
        if(c.getState()==Call.STATE_ACTIVE&&c.getDetails().getConnectTimeMillis()>0){Chronometer clock=new Chronometer(this);clock.setTextColor(Ui.MUTED);clock.setTextSize(20);clock.setGravity(Gravity.CENTER);clock.setBase(SystemClock.elapsedRealtime()-Math.max(0,System.currentTimeMillis()-c.getDetails().getConnectTimeMillis()));root.addView(clock);clock.start();}
        boolean ring=c.getState()==Call.STATE_RINGING;Ui.gap(this,root,16);
        if(ring){LinearLayout line=Ui.row(this);root.addView(line);Ui.weight(Ui.action(this,line,t("Refuser","Decline"),Ui.RED,Ui.TEXT,()->c.reject(false,null)));Ui.weight(Ui.action(this,line,t("Répondre","Answer"),Ui.GREEN,Ui.BG,()->c.answer(VideoProfile.STATE_AUDIO_ONLY)));}
        else{
            LinearLayout panel=Ui.card(this,root);CallAudioState audio=s.getCallAudioState();
            if(audio!=null){LinearLayout row=Ui.row(this);panel.addView(row);Ui.weight(Ui.action(this,row,audio.isMuted()?t("Micro coupé","Muted"):t("Micro","Mute"),audio.isMuted()?Ui.BLUE:Ui.BG,audio.isMuted()?Ui.BG:Ui.TEXT,()->s.setMuted(!audio.isMuted())));
                Ui.weight(Ui.button(this,row,t("Audio","Audio"),()->{ArrayList<String> names=new ArrayList<>();ArrayList<Integer> routes=new ArrayList<>();int[] ids={CallAudioState.ROUTE_EARPIECE,CallAudioState.ROUTE_SPEAKER,CallAudioState.ROUTE_BLUETOOTH,CallAudioState.ROUTE_WIRED_HEADSET};String[] labels={t("Écouteur","Earpiece"),t("Haut-parleur","Speaker"),"Bluetooth",t("Casque filaire","Wired headset")};for(int i=0;i<ids.length;i++)if((audio.getSupportedRouteMask()&ids[i])!=0){names.add(labels[i]);routes.add(ids[i]);}if(!names.isEmpty())new android.app.AlertDialog.Builder(this).setTitle(t("Sortie audio","Audio route")).setItems(names.toArray(new String[0]),(d,i)->s.setAudioRoute(routes.get(i))).show();}));}
            LinearLayout row=Ui.row(this);panel.addView(row);Ui.weight(Ui.button(this,row,t("Clavier","Keypad"),()->{String[] keys={"1","2","3","4","5","6","7","8","9","*","0","#"};new android.app.AlertDialog.Builder(this).setItems(keys,(d,i)->{c.playDtmfTone(keys[i].charAt(0));new android.os.Handler(getMainLooper()).postDelayed(c::stopDtmfTone,180);}).show();}));
            if(c.getDetails().can(Call.Details.CAPABILITY_HOLD))Ui.weight(Ui.button(this,row,c.getState()==Call.STATE_HOLDING?t("Reprendre","Resume"):t("Attente","Hold"),()->{if(c.getState()==Call.STATE_HOLDING)c.unhold();else c.hold();}));
            Ui.caption(this,panel,t("REC • indisponible dans cette version","REC • unavailable in this build"));Ui.action(this,root,t("Raccrocher","End call"),Ui.RED,Ui.TEXT,c::disconnect);
        }
        for(Call item:new ArrayList<>(s.calls)){if(item==c||item.getState()==Call.STATE_DISCONNECTED)continue;LinearLayout other=Ui.card(this,root);Ui.label(this,other,name(item),17);Ui.caption(this,other,state(item));if(item.getState()==Call.STATE_RINGING){Ui.button(this,other,t("Répondre","Answer"),()->item.answer(VideoProfile.STATE_AUDIO_ONLY));Ui.button(this,other,t("Refuser","Decline"),()->item.reject(false,null));}else{if(item.getDetails().can(Call.Details.CAPABILITY_HOLD))Ui.button(this,other,item.getState()==Call.STATE_HOLDING?t("Reprendre","Resume"):t("Attente","Hold"),()->{if(item.getState()==Call.STATE_HOLDING)item.unhold();else item.hold();});Ui.button(this,other,t("Raccrocher","End call"),item::disconnect);}}
    }
}