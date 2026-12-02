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
    final Recorder recorder=new Recorder(); final PrivilegedRecorder privilegedRecorder=new PrivilegedRecorder(this); Call recordingCall;
    boolean remoteOnlyRecording;
    boolean recording(){return recorder.running()||privilegedRecorder.running();}
    android.app.Dialog picker; Call pickerCall; int pickerRoute=-1; boolean foreground=false; android.app.Dialog soundDialog; Call soundCall;
    final android.os.Handler toneHandler=new android.os.Handler(android.os.Looper.getMainLooper()); Call toneCall;
    String t(String f,String e){return Ui.t(f,e);}
    @Override public void onCreate(Bundle b){super.onCreate(b);setShowWhenLocked(true);setTurnScreenOn(true);}
    @Override protected void onNewIntent(android.content.Intent intent){super.onNewIntent(intent);setIntent(intent);if(foreground)render();}
    @Override protected void onResume(){super.onResume();setShowWhenLocked(true);setTurnScreenOn(true);foreground=true;AtomicInCallService.uiChanged=listener;AtomicInCallService service=AtomicInCallService.instance;if(service!=null&&service.current()!=null&&service.current().getState()==Call.STATE_RINGING)service.trace("call activity resumed");render();}
    @Override protected void onPause(){foreground=false;closeSounds();if(AtomicInCallService.uiChanged==listener)AtomicInCallService.uiChanged=null;closePicker();stopTone();stopRecording();super.onPause();}
    String number(Call c){return c.getDetails().getHandlePresentation()!=TelecomManager.PRESENTATION_ALLOWED||c.getDetails().getHandle()==null?t("Numéro inconnu","Unknown number"):c.getDetails().getHandle().getSchemeSpecificPart();}
    String name(Call c){AtomicInCallService service=AtomicInCallService.instance;return service==null?number(c):service.displayName(c);}
    String state(Call c){switch(c.getState()){case Call.STATE_SELECT_PHONE_ACCOUNT:return t("Sélectionner la carte SIM","Select SIM card");case Call.STATE_RINGING:return t("Appel entrant","Incoming call");case Call.STATE_ACTIVE:return t("Appel en cours","Connected");case Call.STATE_HOLDING:return t("En attente","On hold");case Call.STATE_DIALING:case Call.STATE_CONNECTING:return t("Connexion…","Connecting…");default:return t("Appel","Call");}}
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
    @SuppressWarnings("deprecation")
    List<PhoneAccountHandle> offeredAccounts(Call c){
        Bundle extras=c.getDetails().getIntentExtras();
        ArrayList<PhoneAccountHandle> offered=extras==null?null:extras.getParcelableArrayList(Call.AVAILABLE_PHONE_ACCOUNTS);
        if(offered==null||offered.isEmpty()){
            extras=c.getDetails().getExtras();
            offered=extras==null?null:extras.getParcelableArrayList(Call.AVAILABLE_PHONE_ACCOUNTS);
        }
        if(offered!=null&&!offered.isEmpty())return new ArrayList<>(offered);
        // Some vendor Telecom implementations omit the candidate extras.
        // READ_PHONE_STATE is a runtime permission; do not query Telecom without it.
        if(checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            return Collections.emptyList();
        try{
            List<PhoneAccountHandle> live=getSystemService(TelecomManager.class).getCallCapablePhoneAccounts();
            List<PhoneAccountHandle> fallback=new ArrayList<>();
            for(PhoneAccountHandle h:live){
                PhoneAccount a=getSystemService(TelecomManager.class).getPhoneAccount(h);
                if(a!=null&&a.hasCapabilities(PhoneAccount.CAPABILITY_SIM_SUBSCRIPTION)&&a.supportsUriScheme("tel"))fallback.add(h);
            }
            return fallback;
        }catch(SecurityException e){return Collections.emptyList();}
        catch(RuntimeException e){return Collections.emptyList();}
    }
    void showSimChoices(LinearLayout root,Call c){
        List<PhoneAccountHandle> offered=offeredAccounts(c);
        LinearLayout group=Ui.card(this,root);
        Ui.title(this,group,t("Sélectionner la carte SIM","Select SIM card"));
        Ui.caption(this,group,t("Choisissez la ligne pour continuer cet appel.","Choose the line to continue this call."));
        int i=0;
        for(PhoneAccountHandle h:offered){
            String label=t("SIM / eSIM ","SIM / eSIM ")+(++i);
            try{PhoneAccount a=getSystemService(TelecomManager.class).getPhoneAccount(h);if(a!=null&&a.getLabel()!=null)label=a.getLabel().toString();}catch(RuntimeException ignored){}
            CallDesign.primary(this,group,CallDesign.SIM,label,Ui.PANEL,()->{
                if(!current(c)||c.getState()!=Call.STATE_SELECT_PHONE_ACCOUNT||!offeredAccounts(c).contains(h))return;
                try{c.phoneAccountSelected(h,false);}catch(RuntimeException e){Ui.toast(this,t("Sélection refusée par Android","Android rejected account selection"));}
            });
        }
        if(offered.isEmpty()){
            Ui.caption(this,group,t("Aucune ligne disponible pour le moment. Actualisez ou vérifiez les autorisations téléphone.","No line available yet. Refresh or check phone permissions."));
            Ui.button(this,group,t("Actualiser les SIM","Refresh SIMs"),this::render);
            if(checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                Ui.button(this,group,t("Autoriser l’accès aux SIM","Allow SIM access"),()->requestPermissions(new String[]{android.Manifest.permission.READ_PHONE_STATE},72));
        }
    }
    void closeSounds(){if(soundDialog!=null){soundDialog.dismiss();soundDialog=null;soundCall=null;}}
    boolean soundAllowed(Call c){
        AtomicInCallService service=AtomicInCallService.instance;
        if(c==null||service==null||service.calls.size()!=1||c.getState()!=Call.STATE_ACTIVE)return false;
        try{
            android.net.Uri handle=c.getDetails().getHandle();
            if(handle==null||!"tel".equals(handle.getScheme()))return false;
            String n=handle.getSchemeSpecificPart();
            return !android.telephony.PhoneNumberUtils.isEmergencyNumber(n)&&!getSystemService(android.telephony.TelephonyManager.class).isEmergencyNumber(n);
        }catch(RuntimeException e){return false;}
    }
    void openSounds(Call c){
        if(!current(c)||!soundAllowed(c)||recording()||privilegedRecorder.busy())return;
        if(!PrivilegedSound.ready()){Ui.toast(this,t("Autorisez Shizuku ou Sui dans les fonctions avancées avant l’appel.","Authorize Shizuku or Sui in advanced features before the call."));return;}
        closeSounds();soundCall=c;soundDialog=Advanced.showSounds(this,true);
    }
    void render(){
        if(!foreground)return;
        try{renderFull();}catch(RuntimeException error){
            AtomicInCallService service=AtomicInCallService.instance;Call c=service==null?null:service.current();
            if(c==null||c.getState()!=Call.STATE_RINGING)throw error;
            service.trace("ring UI fallback "+error.getClass().getSimpleName());
            renderEmergencyIncoming(c);
        }
    }
    private void renderEmergencyIncoming(Call c){
        // Independent, minimal incoming UI if the themed layout cannot be built.
        LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setGravity(Gravity.CENTER);layout.setPadding(24,24,24,24);
        TextView label=new TextView(this);label.setText(t("Appel entrant","Incoming call"));label.setTextSize(24);layout.addView(label);
        Button answer=new Button(this);answer.setText(t("Répondre","Answer"));layout.addView(answer,new LinearLayout.LayoutParams(-1,-2));answer.setOnClickListener(v->{if(current(c)&&c.getState()==Call.STATE_RINGING)c.answer(VideoProfile.STATE_AUDIO_ONLY);});
        Button decline=new Button(this);decline.setText(t("Refuser","Decline"));layout.addView(decline,new LinearLayout.LayoutParams(-1,-2));decline.setOnClickListener(v->{if(current(c)&&c.getState()==Call.STATE_RINGING)c.reject(false,null);});
        setContentView(layout);
    }
    private void renderFull(){
        if(!foreground)return;
        AtomicInCallService s=AtomicInCallService.instance;Call c=s==null?null:s.current();if(soundDialog!=null&&(c==null||c!=soundCall||!soundAllowed(c)))closeSounds();
        if(picker!=null&&(c!=pickerCall||c==null||c.getState()==Call.STATE_DISCONNECTED||c.getState()==Call.STATE_DISCONNECTING||(c.getState()!=Call.STATE_ACTIVE&&pickerRoute==-1)))closePicker();
        
        if(recording()&&(c!=recordingCall||c==null||!soundAllowed(c)))stopRecording();if(c==null){closePicker();finish();return;}
        LinearLayout frame=Ui.frame(this);LinearLayout root=Ui.content(this,frame);
        LinearLayout header=Ui.row(this);root.addView(header);ImageView brand=new ImageView(this);brand.setImageResource(R.drawable.ic_atomic_phone);header.addView(brand,new LinearLayout.LayoutParams(Ui.dp(this,28),Ui.dp(this,28)));TextView title=Ui.text(this,t("Téléphone","Phone"),17,Ui.TEXT,true);title.setPadding(Ui.dp(this,10),0,0,0);header.addView(title);
        Ui.gap(this,root,14);
        LinearLayout avatar=Ui.column(this);avatar.setGravity(Gravity.CENTER);android.graphics.drawable.GradientDrawable halo=Ui.shape(this,Ui.mix(Ui.PANEL,Ui.BLUE),64);halo.setStroke(Ui.dp(this,1),Ui.BLUE);avatar.setBackground(halo);
        LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(Ui.dp(this,94),Ui.dp(this,94));ap.gravity=Gravity.CENTER;root.addView(avatar,ap);
        String display=name(c),n=number(c);if(!display.equals(n)&&!display.trim().isEmpty()){String initials=RecentCallsView.initials(display);TextView letter=Ui.text(this,initials,30,Ui.foreground(Ui.mix(Ui.PANEL,Ui.BLUE)),true);Ui.center(letter);avatar.addView(letter);}else{avatar.addView(CallDesign.icon(this,CallDesign.PERSON,Ui.foreground(Ui.mix(Ui.PANEL,Ui.BLUE))),new LinearLayout.LayoutParams(Ui.dp(this,42),Ui.dp(this,42)));}
        Ui.gap(this,root,10);Ui.center(Ui.label(this,root,display,28));if(!display.equals(n))Ui.center(Ui.label(this,root,n,16));CallerBadge.render(this,root,CallerBadge.raw(c));TextView status=Ui.label(this,root,state(c),16);Ui.center(status);status.setTextColor(Ui.MUTED);
        String line=lineName(c);if(!line.isEmpty()){TextView carrier=Ui.text(this,line,12,Ui.foreground(Ui.PANEL),true);Ui.center(carrier);carrier.setBackground(Ui.shape(this,Ui.PANEL,14));carrier.setPadding(Ui.dp(this,12),Ui.dp(this,6),Ui.dp(this,12),Ui.dp(this,6));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.gravity=Gravity.CENTER;root.addView(carrier,lp);}
        if(c.getState()==Call.STATE_ACTIVE&&c.getDetails().getConnectTimeMillis()>0){Chronometer clock=new Chronometer(this);clock.setTextColor(Ui.TEXT);clock.setTextSize(20*Ui.scale);clock.setGravity(Gravity.CENTER);clock.setBase(SystemClock.elapsedRealtime()-Math.max(0,System.currentTimeMillis()-c.getDetails().getConnectTimeMillis()));root.addView(clock);clock.start();}
        boolean ring=c.getState()==Call.STATE_RINGING;Ui.gap(this,root,16);
        if(c.getState()==Call.STATE_SELECT_PHONE_ACCOUNT){showSimChoices(root,c);}
        else if(!ring){
            LinearLayout controls=Ui.row(this);root.addView(controls);
            boolean mute=s.isMicMuted();int route=s.route(),mask=s.routeMask(),next=AudioCycle.next(route,mask);
            CallDesign.tile(this,controls,mute?CallDesign.MUTED_MIC:CallDesign.MIC,mute?t("Micro coupé","Muted"):t("Micro","Mic"),mute,s.hasAudio(),()->{if(current(c))s.setMuted(!s.isMicMuted());});
            CallDesign.tile(this,controls,CallDesign.KEYPAD,t("Clavier","Keypad"),picker!=null&&pickerRoute==-1,c.getState()==Call.STATE_ACTIVE,()->keypad(c));
            boolean held=c.getState()==Call.STATE_HOLDING;
            CallDesign.tile(this,controls,held?CallDesign.RESUME:CallDesign.HOLD,held?t("Reprendre","Resume"):t("Attente","Hold"),held,c.getDetails().can(Call.Details.CAPABILITY_HOLD)||held,()->{if(current(c)){if(c.getState()==Call.STATE_HOLDING)c.unhold();else if(c.getDetails().can(Call.Details.CAPABILITY_HOLD))c.hold();}});
            boolean changing=s.pendingRoute!=0;
            CallDesign.tile(this,controls,routeIcon(route),routeName(route),route==CallAudioState.ROUTE_SPEAKER||route==CallAudioState.ROUTE_BLUETOOTH||route==CallAudioState.ROUTE_WIRED_HEADSET,!changing&&next!=0&&next!=route&&s.canChangeRoute(c),()->{if(current(c))s.cycleAudio(c);});
            if(changing)Ui.caption(this,root,t("Changement audio en cours…","Changing audio output…"));
            else if(next!=0&&next!=route&&s.canChangeRoute(c))Ui.caption(this,root,t("Audio : appuyez pour passer à ","Audio: tap to switch to ")+routeName(next));
            Ui.gap(this,root,8);
            if(Advanced.soundboard(this)&&soundAllowed(c)&&!recording()&&!privilegedRecorder.busy())CallDesign.primary(this,root,CallDesign.MUSIC,"Soundboard",Ui.PANEL,()->openSounds(c));
            if(recording()){
                // A fixed REC indicator and stop action are rendered in the footer below.
            }else if(c.getState()==Call.STATE_ACTIVE&&s.calls.size()==1){
                if(privilegedRecorder.busy())Ui.caption(this,root,t("Finalisation de l’enregistrement…","Finalizing recording…"));
                else if(soundAllowed(c)&&(PrivilegedRecorder.ready()||Recorder.supported(this)))CallDesign.primary(this,root,CallDesign.RECORD,PrivilegedRecorder.ready()?t("Enregistrer • Shizuku","Record • Shizuku"):t("Enregistrer (REC)","Record (REC)"),Ui.PANEL,()->confirmRecording(c));
                else if(soundAllowed(c))Ui.caption(this,root,t("REC : activez Shizuku dans les fonctions avancées.","REC: enable Shizuku in advanced features."));
            }
        }
        for(Call item:new ArrayList<>(s.calls)){if(item==c||item.getState()==Call.STATE_DISCONNECTED)continue;LinearLayout other=Ui.card(this,root);Ui.label(this,other,name(item),17);Ui.caption(this,other,state(item));CallerBadge.render(this,other,CallerBadge.raw(item));if(item.getState()==Call.STATE_RINGING){Ui.button(this,other,t("Répondre","Answer"),()->item.answer(VideoProfile.STATE_AUDIO_ONLY));Ui.button(this,other,t("Refuser","Decline"),()->item.reject(false,null));}else{if(item.getDetails().can(Call.Details.CAPABILITY_HOLD)||item.getState()==Call.STATE_HOLDING)Ui.button(this,other,item.getState()==Call.STATE_HOLDING?t("Reprendre","Resume"):t("Attente","Hold"),()->{if(item.getState()==Call.STATE_HOLDING)item.unhold();else item.hold();});Ui.button(this,other,t("Raccrocher","End call"),item::disconnect);}}
        LinearLayout footer=Ui.column(this);footer.setPadding(Ui.dp(this,16),Ui.dp(this,8),Ui.dp(this,16),Ui.dp(this,12));frame.addView(footer);
        if(recording()||privilegedRecorder.busy()){
            TextView warning=Ui.text(this,recording()?(remoteOnlyRecording?t("● REC — Interlocuteur uniquement","● REC — Remote party only"):t("● REC — Les deux voix","● REC — Both voices")):t("REC — Arrêt en cours","REC — Stopping"),16,0xffffffff,true);warning.setBackground(Ui.shape(this,0xffa82035,12));warning.setPadding(Ui.dp(this,12),Ui.dp(this,8),Ui.dp(this,12),Ui.dp(this,8));footer.addView(warning);
            if(recording())CallDesign.primary(this,footer,CallDesign.RECORD,t("Arrêter REC","Stop REC"),0xffa82035,()->{stopRecording();render();});
        }
        if(ring){CallDesign.primary(this,footer,CallDesign.ANSWER,t("Répondre","Answer"),Ui.GREEN,()->{if(current(c))c.answer(VideoProfile.STATE_AUDIO_ONLY);});CallDesign.primary(this,footer,CallDesign.END,t("Refuser","Decline"),Ui.RED,()->{if(current(c))c.reject(false,null);});}
        else CallDesign.primary(this,footer,CallDesign.END,t("Raccrocher","End call"),Ui.RED,()->{if(current(c)){closeSounds();stopRecording();c.disconnect();}});
    }
    void confirmRecording(Call c){
        if(!soundAllowed(c)||recording()||privilegedRecorder.busy()||(!PrivilegedRecorder.ready()&&!Recorder.supported(this)))return;
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},71);return;
        }
        final boolean shizuku=PrivilegedRecorder.ready();
        String[] modes=shizuku?new String[]{t("Les deux voix","Both voices"),t("Interlocuteur uniquement (expérimental)","Remote party only (experimental)")}:new String[]{t("Les deux voix","Both voices")};
        final int[] choice={0};
        new android.app.AlertDialog.Builder(this).setTitle(t("Choisir les voix à enregistrer","Choose voices to record"))
            .setSingleChoiceItems(modes,0,(d,w)->choice[0]=w)
            .setNegativeButton(t("Annuler","Cancel"),null)
            .setPositiveButton(t("Continuer","Continue"),(d,w)->consentRecording(c,choice[0]==1)).show();
    }
    void consentRecording(Call c,boolean remoteOnly){
        if(!current(c)||!soundAllowed(c))return;
        new android.app.AlertDialog.Builder(this).setTitle(t("Enregistrer la conversation ?","Record this call?"))
            .setMessage((remoteOnly?t("Mode : interlocuteur uniquement. Vérifiez le résultat : le firmware peut mélanger les voix.","Mode: remote party only. Verify the result: firmware may mix voices."):t("Mode : les deux voix.","Mode: both voices."))+"\n\n"+t("Informez votre interlocuteur et obtenez son consentement avant de continuer. Le fichier reste sur cet appareil sauf export volontaire. La capture s’arrête si l’écran d’appel est quitté ou si l’appel change.","Inform the other party and obtain consent before continuing. The file stays on this device unless explicitly exported. Capture stops when leaving this screen or when the call changes."))
            .setNegativeButton(t("Annuler","Cancel"),null).setPositiveButton(t("Consentement obtenu — REC","Consent obtained — REC"),(d,w)->{
                AtomicInCallService s=AtomicInCallService.instance;
                if(s==null||s.current()!=c||s.calls.size()!=1||c.getState()!=Call.STATE_ACTIVE||!foreground||isFinishing()||isDestroyed())return;
                if(!soundAllowed(c)||recording()||privilegedRecorder.busy())return;
                if(remoteOnly&&!PrivilegedRecorder.ready()){Ui.toast(this,t("Shizuku indisponible","Shizuku unavailable"));return;}
                closeSounds();recordingCall=c;remoteOnlyRecording=remoteOnly;
                if(PrivilegedRecorder.ready()){
                    boolean started=privilegedRecorder.start(remoteOnly,(saved,error)->{
                        recordingCall=null;
                        if(!isDestroyed()){Ui.toast(this,saved?t("Enregistrement conservé • vérifiez les voix","Recording saved • verify voices"):t("REC : ","REC: ")+(error.isEmpty()?t("Capture arrêtée","Capture stopped"):error));if(foreground&&!isFinishing())render();}
                    });
                    if(started)render();else{recordingCall=null;Ui.toast(this,t("Impossible de démarrer Shizuku REC","Could not start Shizuku REC"));}
                }else if(!remoteOnly&&recorder.start(this,()->{recordingCall=null;Ui.toast(this,t("Capture interrompue","Recording interrupted"));render();})){render();}
                else{recordingCall=null;Ui.toast(this,t("Impossible de démarrer la capture","Could not start recording"));}
            }).show();
    }
    void stopRecording(){privilegedRecorder.stop();if(recorder.running()){boolean saved=recorder.stop();Ui.toast(this,saved?t("Enregistrement conservé","Recording saved"):t("Enregistrement incomplet, supprimé","Incomplete recording discarded"));}recordingCall=null;}
    @Override public void onRequestPermissionsResult(int req,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(req,permissions,grants);
        if(req==72){render();return;}
        if(req==71&&grants.length>0&&grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)Ui.toast(this,t("Appuyez à nouveau sur REC pour confirmer le consentement.","Tap REC again to confirm consent."));
    }
}