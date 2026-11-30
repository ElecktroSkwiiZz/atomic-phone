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
    final Recorder recorder=new Recorder(); Call recordingCall;
    android.app.Dialog picker; Call pickerCall; int pickerRoute=-1; boolean foreground=false;
    final android.os.Handler toneHandler=new android.os.Handler(android.os.Looper.getMainLooper()); Call toneCall;
    String t(String f,String e){return Ui.t(f,e);}
    @Override public void onCreate(Bundle b){super.onCreate(b);setShowWhenLocked(true);setTurnScreenOn(true);}
    @Override protected void onResume(){super.onResume();foreground=true;AtomicInCallService.uiChanged=listener;render();}
    @Override protected void onPause(){foreground=false;if(AtomicInCallService.uiChanged==listener)AtomicInCallService.uiChanged=null;closePicker();stopTone();stopRecording();super.onPause();}
    String number(Call c){return c.getDetails().getHandle()==null?t("Numéro inconnu","Unknown number"):c.getDetails().getHandle().getSchemeSpecificPart();}
    String name(Call c){CharSequence n=c.getDetails().getCallerDisplayName();return n!=null&&n.length()>0?n.toString():number(c);}
    String state(Call c){switch(c.getState()){case Call.STATE_RINGING:return t("Appel entrant","Incoming call");case Call.STATE_ACTIVE:return t("Appel en cours","Connected");case Call.STATE_HOLDING:return t("En attente","On hold");case Call.STATE_DIALING:case Call.STATE_CONNECTING:return t("Connexion…","Connecting…");default:return t("Appel","Call");}}
    String routeName(int route){
        switch(route){
            case CallAudioState.ROUTE_EARPIECE:return t("Écouteur","Earpiece");
            case CallAudioState.ROUTE_SPEAKER:return t("Haut-parleur","Speaker");
            case CallAudioState.ROUTE_BLUETOOTH:return "Bluetooth";
            case CallAudioState.ROUTE_WIRED_HEADSET:return t("Casque","Headset");
            default:return t("Audio","Audio");
        }
    }
    int routeIcon(int route){
        switch(route){
            case CallAudioState.ROUTE_SPEAKER:return CallDesign.SPEAKER;
            case CallAudioState.ROUTE_BLUETOOTH:return CallDesign.BLUETOOTH;
            case CallAudioState.ROUTE_WIRED_HEADSET:return CallDesign.HEADSET;
            default:return CallDesign.EAR;
        }
    }
    void closePicker(){android.app.Dialog old=picker;picker=null;pickerCall=null;pickerRoute=-1;stopTone();if(old!=null&&old.isShowing())old.dismiss();}
    void bindPicker(android.app.Dialog dialog,Call call,int route){picker=dialog;pickerCall=call;pickerRoute=route;dialog.setOnDismissListener(d->{if(picker==dialog){picker=null;pickerCall=null;pickerRoute=-1;stopTone();}});}
    boolean current(Call c){AtomicInCallService s=AtomicInCallService.instance;return foreground&&c!=null&&s!=null&&s.current()==c&&c.getState()!=Call.STATE_DISCONNECTED&&c.getState()!=Call.STATE_DISCONNECTING;}
    void audioPicker(Call c){
        AtomicInCallService s=AtomicInCallService.instance;if(s==null||!current(c))return;
        CallAudioState audio=s.getCallAudioState();if(audio==null)return;closePicker();
        int[] ids={CallAudioState.ROUTE_EARPIECE,CallAudioState.ROUTE_SPEAKER,CallAudioState.ROUTE_BLUETOOTH,CallAudioState.ROUTE_WIRED_HEADSET};
        String[] desc={t("Son dans l’écouteur du téléphone","Sound through the phone earpiece"),t("Son diffusé par le téléphone","Sound through the phone speaker"),t("Appareil Bluetooth disponible","Available Bluetooth device"),t("Casque ou écouteurs filaires connectés","Connected wired headset or earphones")};
        ArrayList<CallDesign.Choice> options=new ArrayList<>();ArrayList<Integer> routes=new ArrayList<>();int selected=-1;
        for(int i=0;i<ids.length;i++)if((audio.getSupportedRouteMask()&ids[i])!=0){
            if(audio.getRoute()==ids[i])selected=routes.size();routes.add(ids[i]);options.add(new CallDesign.Choice(routeIcon(ids[i]),routeName(ids[i]),desc[i]));
        }
        if(options.isEmpty()){Ui.toast(this,t("Aucune sortie disponible","No available audio route"));return;}
        android.app.Dialog dialog=CallDesign.choices(this,t("Sortie audio","Audio output"),t("Choisissez où entendre votre interlocuteur","Choose where to hear the other party"),options.toArray(new CallDesign.Choice[0]),selected,index->{
            AtomicInCallService live=AtomicInCallService.instance;if(live==null||!current(c))return;
            CallAudioState fresh=live.getCallAudioState();int route=routes.get(index);
            if(fresh==null||(fresh.getSupportedRouteMask()&route)==0){Ui.toast(this,t("Cette sortie n’est plus disponible","This audio route is no longer available"));return;}
            try{live.setAudioRoute(route);}catch(RuntimeException e){Ui.toast(this,t("Impossible de changer la sortie audio","Could not change audio route"));}
        });
        bindPicker(dialog,c,audio.getRoute());
    }
    void stopTone(){toneHandler.removeCallbacksAndMessages(null);if(toneCall!=null){try{toneCall.stopDtmfTone();}catch(RuntimeException ignored){}toneCall=null;}}
    void keypad(Call c){
        if(!current(c)||c.getState()!=Call.STATE_ACTIVE)return;closePicker();
        CallDesign.Sheet sheet=new CallDesign.Sheet(this,t("Clavier d’appel","In-call keypad"),t("Pour les menus vocaux et services automatisés","For voice menus and automated services"));
        TextView input=Ui.text(this,"",22,Ui.TEXT,true);input.setSingleLine(true);input.setEllipsize(android.text.TextUtils.TruncateAt.START);Ui.center(input);sheet.body.addView(input,new LinearLayout.LayoutParams(-1,Ui.dp(this,42)));
        String[] keys={"1","2","3","4","5","6","7","8","9","*","0","#"};String[] letters={"","ABC","DEF","GHI","JKL","MNO","PQRS","TUV","WXYZ","","",""};
        StringBuilder digits=new StringBuilder();
        for(int row=0;row<4;row++){LinearLayout line=Ui.row(this);sheet.body.addView(line);for(int col=0;col<3;col++){int i=row*3+col;Ui.key(this,line,keys[i],letters[i],()->{
            if(!current(c)||c.getState()!=Call.STATE_ACTIVE){closePicker();return;}
            stopTone();try{c.playDtmfTone(keys[i].charAt(0));toneCall=c;toneHandler.postDelayed(this::stopTone,180);digits.append(keys[i]);if(digits.length()>32)digits.deleteCharAt(0);input.setText(digits.toString());}catch(RuntimeException e){stopTone();Ui.toast(this,t("Tonalité indisponible","Tone unavailable"));}
        });}}
        sheet.show(this);bindPicker(sheet.dialog,c,-1);
    }
    String lineName(Call c){
        if(checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return "";
        PhoneAccountHandle handle=c.getDetails().getAccountHandle();if(handle==null)return "";
        try{PhoneAccount account=getSystemService(TelecomManager.class).getPhoneAccount(handle);return account==null||account.getLabel()==null?"":account.getLabel().toString();}catch(SecurityException e){return "";}catch(RuntimeException e){return "";}
    }
    void render(){
        if(!foreground)return;
        AtomicInCallService s=AtomicInCallService.instance;Call c=s==null?null:s.current();
        if(picker!=null&&(c!=pickerCall||c==null||c.getState()==Call.STATE_DISCONNECTED||c.getState()==Call.STATE_DISCONNECTING||(c.getState()!=Call.STATE_ACTIVE&&pickerRoute==-1)))closePicker();
        if(picker!=null&&pickerRoute!=-1&&s!=null){CallAudioState fresh=s.getCallAudioState();if(fresh==null||fresh.getRoute()!=pickerRoute)closePicker();}
        if(recorder.running()&&(c!=recordingCall||c==null||c.getState()!=Call.STATE_ACTIVE||s.calls.size()!=1))stopRecording();if(c==null){closePicker();finish();return;}
        LinearLayout frame=Ui.frame(this);LinearLayout root=Ui.content(this,frame);
        LinearLayout header=Ui.row(this);root.addView(header);ImageView brand=new ImageView(this);brand.setImageResource(R.drawable.ic_atomic_phone);header.addView(brand,new LinearLayout.LayoutParams(Ui.dp(this,28),Ui.dp(this,28)));TextView title=Ui.text(this,t("Téléphone","Phone"),17,Ui.TEXT,true);title.setPadding(Ui.dp(this,10),0,0,0);header.addView(title);
        Ui.gap(this,root,14);
        LinearLayout avatar=Ui.column(this);avatar.setGravity(Gravity.CENTER);android.graphics.drawable.GradientDrawable halo=Ui.shape(this,Ui.mix(Ui.PANEL,Ui.BLUE),64);halo.setStroke(Ui.dp(this,1),Ui.BLUE);avatar.setBackground(halo);
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(Ui.dp(this,94),Ui.dp(this,94));ap.gravity=Gravity.CENTER;root.addView(avatar,ap);
        String display=name(c),n=number(c);if(!display.equals(n)&&!display.trim().isEmpty()){String[] words=display.trim().split("\\s+");String initials=words[0].substring(0,1)+(words.length>1?words[words.length-1].substring(0,1):"");TextView letter=Ui.text(this,initials.toUpperCase(Locale.ROOT),30,Ui.foreground(Ui.mix(Ui.PANEL,Ui.BLUE)),true);Ui.center(letter);avatar.addView(letter);}else{avatar.addView(CallDesign.icon(this,CallDesign.PERSON,Ui.foreground(Ui.mix(Ui.PANEL,Ui.BLUE))),new LinearLayout.LayoutParams(Ui.dp(this,42),Ui.dp(this,42)));}
        Ui.gap(this,root,10);Ui.center(Ui.label(this,root,display,28));if(!display.equals(n))Ui.center(Ui.label(this,root,n,16));TextView status=Ui.label(this,root,state(c),16);Ui.center(status);status.setTextColor(Ui.MUTED);
        String line=lineName(c);if(!line.isEmpty()){TextView carrier=Ui.text(this,line,12,Ui.foreground(Ui.PANEL),true);Ui.center(carrier);carrier.setBackground(Ui.shape(this,Ui.PANEL,14));carrier.setPadding(Ui.dp(this,12),Ui.dp(this,6),Ui.dp(this,12),Ui.dp(this,6));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.gravity=Gravity.CENTER;root.addView(carrier,lp);}
        if(c.getState()==Call.STATE_ACTIVE&&c.getDetails().getConnectTimeMillis()>0){Chronometer clock=new Chronometer(this);clock.setTextColor(Ui.TEXT);clock.setTextSize(20*Ui.scale);clock.setGravity(Gravity.CENTER);clock.setBase(SystemClock.elapsedRealtime()-Math.max(0,System.currentTimeMillis()-c.getDetails().getConnectTimeMillis()));root.addView(clock);clock.start();}
        boolean ring=c.getState()==Call.STATE_RINGING;Ui.gap(this,root,16);
        if(!ring){
            CallAudioState audio=s.getCallAudioState();LinearLayout controls=Ui.row(this);root.addView(controls);
            boolean mute=audio!=null&&audio.isMuted();int route=audio==null?0:audio.getRoute();
            CallDesign.tile(this,controls,mute?CallDesign.MUTED_MIC:CallDesign.MIC,mute?t("Micro coupé","Muted"):t("Micro","Mic"),mute,audio!=null,()->{if(current(c)){CallAudioState fresh=s.getCallAudioState();if(fresh!=null)s.setMuted(!fresh.isMuted());}});
            CallDesign.tile(this,controls,CallDesign.KEYPAD,t("Clavier","Keypad"),picker!=null&&pickerRoute==-1,c.getState()==Call.STATE_ACTIVE,()->keypad(c));
            boolean held=c.getState()==Call.STATE_HOLDING;
            CallDesign.tile(this,controls,held?CallDesign.RESUME:CallDesign.HOLD,held?t("Reprendre","Resume"):t("Attente","Hold"),held,c.getDetails().can(Call.Details.CAPABILITY_HOLD)||held,()->{if(current(c)){if(c.getState()==Call.STATE_HOLDING)c.unhold();else if(c.getDetails().can(Call.Details.CAPABILITY_HOLD))c.hold();}});
            CallDesign.tile(this,controls,routeIcon(route),routeName(route),route==CallAudioState.ROUTE_SPEAKER||route==CallAudioState.ROUTE_BLUETOOTH,audio!=null,()->audioPicker(c));
            Ui.gap(this,root,8);
            if(recorder.running()){
                TextView warning=Ui.text(this,t("● REC — Enregistrement en cours","● REC — Recording in progress"),16,0xffffffff,true);warning.setBackground(Ui.shape(this,0xffa82035,12));warning.setPadding(Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12),Ui.dp(this,12));root.addView(warning);
                CallDesign.primary(this,root,CallDesign.RECORD,t("Arrêter REC","Stop REC"),0xffa82035,()->{stopRecording();render();});
            }else if(c.getState()==Call.STATE_ACTIVE&&s.calls.size()==1){
                if(Recorder.supported(this))CallDesign.primary(this,root,CallDesign.RECORD,t("Enregistrer (REC)","Record (REC)"),Ui.PANEL,()->confirmRecording(c));
                else Ui.caption(this,root,t("REC indisponible sur cet appareil","REC unavailable on this device"));
            }
        }
        for(Call item:new ArrayList<>(s.calls)){if(item==c||item.getState()==Call.STATE_DISCONNECTED)continue;LinearLayout other=Ui.card(this,root);Ui.label(this,other,name(item),17);Ui.caption(this,other,state(item));if(item.getState()==Call.STATE_RINGING){Ui.button(this,other,t("Répondre","Answer"),()->item.answer(VideoProfile.STATE_AUDIO_ONLY));Ui.button(this,other,t("Refuser","Decline"),()->item.reject(false,null));}else{if(item.getDetails().can(Call.Details.CAPABILITY_HOLD)||item.getState()==Call.STATE_HOLDING)Ui.button(this,other,item.getState()==Call.STATE_HOLDING?t("Reprendre","Resume"):t("Attente","Hold"),()->{if(item.getState()==Call.STATE_HOLDING)item.unhold();else item.hold();});Ui.button(this,other,t("Raccrocher","End call"),item::disconnect);}}
        LinearLayout footer=Ui.column(this);footer.setPadding(Ui.dp(this,16),Ui.dp(this,8),Ui.dp(this,16),Ui.dp(this,12));frame.addView(footer);
        if(ring){CallDesign.primary(this,footer,CallDesign.ANSWER,t("Répondre","Answer"),Ui.GREEN,()->{if(current(c))c.answer(VideoProfile.STATE_AUDIO_ONLY);});CallDesign.primary(this,footer,CallDesign.END,t("Refuser","Decline"),Ui.RED,()->{if(current(c))c.reject(false,null);});}
        else CallDesign.primary(this,footer,CallDesign.END,t("Raccrocher","End call"),Ui.RED,()->{if(current(c)){stopRecording();c.disconnect();}});
    }
    void confirmRecording(Call c){
        if(!Recorder.supported(this))return;
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},71);return;
        }
        new android.app.AlertDialog.Builder(this).setTitle(t("Enregistrer la conversation ?","Record this call?"))
            .setMessage(t("Informez votre interlocuteur et obtenez son consentement avant de continuer. Le fichier reste sur cet appareil. La capture s’arrête si l’écran d’appel est quitté ou si l’appel change.","Inform the other party and obtain consent before continuing. The file stays on this device. Recording stops when leaving this screen or when the call changes."))
            .setNegativeButton(t("Annuler","Cancel"),null).setPositiveButton(t("Consentement obtenu — REC","Consent obtained — REC"),(d,w)->{
                AtomicInCallService s=AtomicInCallService.instance;
                if(s==null||s.current()!=c||s.calls.size()!=1||c.getState()!=Call.STATE_ACTIVE||!foreground||isFinishing()||isDestroyed())return;
                if(recorder.start(this,()->{recordingCall=null;Ui.toast(this,t("Capture interrompue","Recording interrupted"));render();})){recordingCall=c;render();}
                else Ui.toast(this,t("Impossible de démarrer la capture","Could not start recording"));
            }).show();
    }
    void stopRecording(){if(recorder.running()){boolean saved=recorder.stop();Ui.toast(this,saved?t("Enregistrement conservé","Recording saved"):t("Enregistrement incomplet, supprimé","Incomplete recording discarded"));}recordingCall=null;}
    @Override public void onRequestPermissionsResult(int req,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(req,permissions,grants);
        if(req==71&&grants.length>0&&grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)Ui.toast(this,t("Appuyez à nouveau sur REC pour confirmer le consentement.","Tap REC again to confirm consent."));
    }
}