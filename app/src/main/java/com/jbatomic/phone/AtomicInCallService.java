package com.jbatomic.phone;
import android.app.*;
import android.content.Intent;
import android.telecom.*;
import android.os.Build;
import java.util.*;
public class AtomicInCallService extends InCallService {
    static AtomicInCallService instance;
    final ArrayList<Call> calls=new ArrayList<>();
    final Map<Call,Call.Callback> callbacks=new HashMap<>();
    static Runnable uiChanged;
    private final Map<Call,String> actionTokens=new IdentityHashMap<>();
    private final Set<Call> wakeAttempts=Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<Call> unlockAttempts=Collections.newSetFromMap(new IdentityHashMap<>());
    private Call notifiedRinging;
    private Call tracedIncoming;
    private boolean screenReceiverRegistered;
    private final android.content.BroadcastReceiver screenReceiver=new android.content.BroadcastReceiver(){
        @Override public void onReceive(android.content.Context context,Intent intent){
            Call c=current();
            if(c==null||c.getState()!=Call.STATE_RINGING)return;
            trace("screen "+intent.getAction());
            // Repost if missing and offer one recovery on user wake/unlock.
            refresh(false);
            if(uiChanged==null&&fullScreenAllowed(AtomicInCallService.this)&&mayPresent()&&unlockAttempts.add(c)){
                trace("wake/unlock launch");openCallScreen();
            }
        }
    };
    void trace(String event){
        try{
            android.content.SharedPreferences p=getSharedPreferences("incoming_diagnostic",0);
            String old=p.getString("events","");
            String line=new java.text.SimpleDateFormat("HH:mm:ss.SSS",Locale.ROOT).format(new Date())+" "+event;
            String value=old.isEmpty()?line:old+"\n"+line;
            if(value.length()>3500)value=value.substring(value.length()-3500);
            p.edit().putString("events",value).apply();
            android.util.Log.i("AtomicIncoming",event);
        }catch(RuntimeException ignored){}
    }
    private void beginTrace(Call c){
        if(tracedIncoming==c)return;
        tracedIncoming=c;
        getSharedPreferences("incoming_diagnostic",0).edit().remove("events").apply();
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        android.os.PowerManager pm=getSystemService(android.os.PowerManager.class);
        trace("ringing; notify="+canNotify(this)+"; fullScreen="+fullScreenAllowed(this)+"; importance="+(channel==null?-1:channel.getImportance())+"; interactive="+pm.isInteractive()+"; locked="+getSystemService(KeyguardManager.class).isKeyguardLocked()+"; interruption="+nm.getCurrentInterruptionFilter());
    }
    private final android.os.Handler incomingHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    static boolean fullScreenAllowed(android.content.Context c){
        return Build.VERSION.SDK_INT<34||c.getSystemService(NotificationManager.class).canUseFullScreenIntent();
    }
    private boolean mayPresent(){
        NotificationManager nm=getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        // Keep user notification and interruption preferences intact.
        return canNotify(this)&&channel!=null&&channel.getImportance()>=NotificationManager.IMPORTANCE_HIGH
            &&nm.getCurrentInterruptionFilter()==NotificationManager.INTERRUPTION_FILTER_ALL;
    }
    private boolean mayOpenLocked(){
        android.os.PowerManager power=getSystemService(android.os.PowerManager.class);
        KeyguardManager keyguard=getSystemService(KeyguardManager.class);
        return fullScreenAllowed(this)&&mayPresent()&&(!power.isInteractive()||keyguard.isKeyguardLocked());
    }
    private Intent callScreen(){
        return new Intent(this,CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_NO_USER_ACTION);
    }
    private void openCallScreen(){try{startActivity(callScreen());}catch(RuntimeException e){trace("launch exception "+e.getClass().getSimpleName());android.util.Log.w("AtomicCalls","Call screen launch unavailable",e);}}
    private PendingIntent screenPendingIntent(boolean ring){
        android.os.Bundle options=null;
        if(Build.VERSION.SDK_INT>=35&&ring&&fullScreenAllowed(this)){
            ActivityOptions o=ActivityOptions.makeBasic();
            o.setPendingIntentCreatorBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
            options=o.toBundle();
        }
        // Explicit immutable intent scoped only to the non-exported call activity.
        return PendingIntent.getActivity(this,ring?10:12,callScreen(),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE,options);
    }
    @Override public void onBringToForeground(boolean showDialpad){super.onBringToForeground(showDialpad);if(current()!=null)openCallScreen();}
    private void lockedFallback(Call c){
        if(uiChanged!=null||!mayOpenLocked()||!wakeAttempts.add(c))return;
        trace("locked launch requested");
        openCallScreen();
        incomingHandler.postDelayed(()->{
            if(!destroyed&&current()==c&&c.getState()==Call.STATE_RINGING&&uiChanged==null&&mayOpenLocked()){
                trace("locked retry");openCallScreen();
            }
        },650);
    }
    private PendingIntent incomingAction(Call c,String action){
        String token=actionTokens.get(c);
        if(token==null){token=UUID.randomUUID().toString();actionTokens.put(c,token);}
        Intent i=new Intent(this,IncomingCallAction.class).setAction(action)
            .setData(android.net.Uri.parse("atomic-call://"+token));
        return PendingIntent.getBroadcast(this,0,i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    void handleIncomingAction(String action,String token){
        if(token==null)return;
        Call c=current();
        if(c==null||c.getState()!=Call.STATE_RINGING||!token.equals(actionTokens.get(c)))return;
        try{
            if(IncomingCallAction.ANSWER.equals(action))c.answer(VideoProfile.STATE_AUDIO_ONLY);
            else if(IncomingCallAction.DECLINE.equals(action))c.reject(false,null);
        }catch(RuntimeException e){android.util.Log.w("AtomicCalls","Incoming action failed",e);}
    }
    private Notification incomingNotification(Call c,PendingIntent screen,boolean update){
        androidx.core.app.Person person=new androidx.core.app.Person.Builder().setName(callerLabel(c)).setImportant(true).build();
        androidx.core.app.NotificationCompat.Builder b=new androidx.core.app.NotificationCompat.Builder(this,CHANNEL)
            .setSmallIcon(R.drawable.ic_call_notification).setContentTitle(Ui.t("Appel entrant","Incoming call"))
            .setContentText(callerLabel(c)).setContentIntent(screen)
            .setCategory(Notification.CATEGORY_CALL).setPriority(androidx.core.app.NotificationCompat.PRIORITY_HIGH)
            .setVisibility(androidx.core.app.NotificationCompat.VISIBILITY_PRIVATE)
            .setOngoing(true).setOnlyAlertOnce(update)
            .setStyle(androidx.core.app.NotificationCompat.CallStyle.forIncomingCall(person,incomingAction(c,IncomingCallAction.DECLINE),incomingAction(c,IncomingCallAction.ANSWER)));
        // SystemUI can display an expanded heads-up even when full-screen access is denied.
        if(!update)b.setFullScreenIntent(screen,true);
        androidx.core.app.Person hidden=new androidx.core.app.Person.Builder().setName(Ui.t("Appel entrant","Incoming call")).setImportant(true).build();
        Notification publicVersion=new androidx.core.app.NotificationCompat.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_call_notification)
            .setContentTitle(Ui.t("Appel entrant","Incoming call")).setContentIntent(screen)
            .setCategory(Notification.CATEGORY_CALL).setVisibility(androidx.core.app.NotificationCompat.VISIBILITY_PUBLIC).setOngoing(true).setOnlyAlertOnce(update)
            .setStyle(androidx.core.app.NotificationCompat.CallStyle.forIncomingCall(hidden,incomingAction(c,IncomingCallAction.DECLINE),incomingAction(c,IncomingCallAction.ANSWER))).build();
        b.setPublicVersion(publicVersion);
        return b.build();
    }
    private static final class ContactResult{
        final String raw;
        final android.os.CancellationSignal cancel=new android.os.CancellationSignal();
        String name="";
        ContactResult(String raw){this.raw=raw;}
    }
    private final Map<Call,ContactResult> contactResults=new IdentityHashMap<>();
    private final java.util.concurrent.ExecutorService contactWorker=java.util.concurrent.Executors.newFixedThreadPool(2);
    private final android.os.Handler contactHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean destroyed;
    private void forgetContact(Call c){ContactResult old=contactResults.remove(c);if(old!=null)old.cancel.cancel();}
    private void resolveContact(Call c){
        String raw=CallerBadge.raw(c);
        if(raw.isEmpty()||!CallContactLookup.permitted(this)){forgetContact(c);return;}
        ContactResult existing=contactResults.get(c);
        if(existing!=null&&existing.raw.equals(raw))return;
        forgetContact(c);
        ContactResult pending=new ContactResult(raw);contactResults.put(c,pending);
        contactWorker.execute(()->{
            String name=CallContactLookup.lookup(this,raw,pending.cancel);
            contactHandler.post(()->{
                if(destroyed||!calls.contains(c)||contactResults.get(c)!=pending||!raw.equals(CallerBadge.raw(c))||!CallContactLookup.permitted(this))return;
                pending.name=name;
                if(!name.isEmpty())refresh(false);
            });
        });
    }
    String displayName(Call c){
        boolean allowed=c.getDetails().getHandlePresentation()==TelecomManager.PRESENTATION_ALLOWED;
        String number=CallerBadge.raw(c);
        String contact="";
        if(allowed&&CallContactLookup.permitted(this)){
            if(Build.VERSION.SDK_INT>=30)contact=CallerNames.clean(c.getDetails().getContactDisplayName());
            ContactResult result=contactResults.get(c);
            if(contact.isEmpty()&&result!=null&&result.raw.equals(number))contact=result.name;
        }
        CharSequence network=allowed&&c.getDetails().getCallerDisplayNamePresentation()==TelecomManager.PRESENTATION_ALLOWED?c.getDetails().getCallerDisplayName():null;
        return CallerNames.choose(allowed,number,contact,allowed?Advanced.lookup(this,number):null,network==null?null:network.toString(),Ui.t("Numéro inconnu","Unknown number"));
    }
    static final String CHANNEL="atomic_calls", ONGOING="atomic_ongoing", MISSED="atomic_missed";
    static void ensureChannels(android.content.Context context){
        NotificationManager nm=context.getSystemService(NotificationManager.class);
        NotificationChannel incoming=new NotificationChannel(CHANNEL,Ui.t("Appels entrants","Incoming calls"),NotificationManager.IMPORTANCE_HIGH);
        incoming.setSound(null,null); // Telecom owns the ringtone; avoid a second sound.
        incoming.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        NotificationChannel ongoing=new NotificationChannel(ONGOING,Ui.t("Appels en cours","Ongoing calls"),NotificationManager.IMPORTANCE_LOW);
        ongoing.setSound(null,null);ongoing.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        NotificationChannel missed=new NotificationChannel(MISSED,Ui.t("Appels manqués","Missed calls"),NotificationManager.IMPORTANCE_DEFAULT);
        missed.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        nm.createNotificationChannels(Arrays.asList(incoming,ongoing,missed));
    }
    static boolean canNotify(android.content.Context context){
        return (Build.VERSION.SDK_INT<33||context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)&&context.getSystemService(NotificationManager.class).areNotificationsEnabled();
    }
    String callerLabel(Call c){
        String name=displayName(c);
        String warning=CallerBadge.notification(this,c);
        if(warning.isEmpty()&&Advanced.lookup(this,CallerBadge.raw(c))!=null)warning=Ui.t("numéro répertorié","listed number");
        return warning.isEmpty()?name:name+" • "+warning;
    }
    void missed(Call c){
        if(!canNotify(this))return;
        Intent intent=new Intent(this,MainActivity.class).putExtra("showRecents",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open=PendingIntent.getActivity(this,11,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,MISSED).setSmallIcon(R.drawable.ic_call_notification).setContentTitle(Ui.t("Appel manqué","Missed call")).setContentText(callerLabel(c)).setCategory(Notification.CATEGORY_MISSED_CALL).setContentIntent(open).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).build();
        try{getSystemService(NotificationManager.class).notify(11,n);}catch(SecurityException ignored){}
    }
    @Override public void onCreate(){super.onCreate();instance=this;getSharedPreferences("incoming_diagnostic",0).edit().putString("service_created",new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date())).apply();ensureChannels(this);
        android.content.IntentFilter filter=new android.content.IntentFilter(Intent.ACTION_SCREEN_ON);filter.addAction(Intent.ACTION_USER_PRESENT);
        try{
            androidx.core.content.ContextCompat.registerReceiver(this,screenReceiver,filter,androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
            screenReceiverRegistered=true;
        }catch(RuntimeException e){android.util.Log.w("AtomicCalls","Screen recovery unavailable",e);}
    }
    private final Set<Call> pendingAnswerVibration=Collections.newSetFromMap(new IdentityHashMap<>());
    private void outgoingConnected(Call c,int state){
        if(state==Call.STATE_ACTIVE&&pendingAnswerVibration.remove(c)&&getSharedPreferences("convenience",0).getBoolean("answer_vibration",false)){
            try{
                android.os.Vibrator vibrator=getSystemService(android.os.Vibrator.class);
                if(vibrator!=null&&vibrator.hasVibrator())vibrator.vibrate(android.os.VibrationEffect.createOneShot(90,android.os.VibrationEffect.DEFAULT_AMPLITUDE));
            }catch(RuntimeException ignored){}
        }else if(state==Call.STATE_DISCONNECTED||state==Call.STATE_DISCONNECTING)pendingAnswerVibration.remove(c);
    }
    @Override public void onCallAdded(Call c){super.onCallAdded(c);calls.add(c);getSharedPreferences("incoming_diagnostic",0).edit().putString("last_delivery",new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date())+" direction="+c.getDetails().getCallDirection()+" state="+c.getState()).apply();if(c.getDetails().getCallDirection()==Call.Details.DIRECTION_OUTGOING&&c.getState()!=Call.STATE_ACTIVE&&c.getState()!=Call.STATE_HOLDING)pendingAnswerVibration.add(c);Call.Callback cb=new Call.Callback(){@Override public void onStateChanged(Call call,int state){if(call==tracedIncoming)trace("state="+state);outgoingConnected(call,state);refresh();}@Override public void onDetailsChanged(Call call,Call.Details d){resolveContact(call);refresh();}};callbacks.put(c,cb);c.registerCallback(cb);resolveContact(c);refresh();}
    @Override public void onCallRemoved(Call c){Call.Callback cb=callbacks.remove(c);if(cb!=null)c.unregisterCallback(cb);calls.remove(c);if(c==tracedIncoming){trace("removed; disconnect="+(c.getDetails().getDisconnectCause()==null?-1:c.getDetails().getDisconnectCause().getCode()));tracedIncoming=null;}if(c==notifiedRinging)notifiedRinging=null;unlockAttempts.remove(c);pendingAnswerVibration.remove(c);actionTokens.remove(c);wakeAttempts.remove(c);if(c.getDetails().getDisconnectCause()!=null&&c.getDetails().getDisconnectCause().getCode()==DisconnectCause.MISSED)missed(c);forgetContact(c);refresh();super.onCallRemoved(c);}
    @Override public void onCallAudioStateChanged(CallAudioState state){super.onCallAudioStateChanged(state);if(pendingRoute!=0&&route()==pendingRoute)clearPending();audioChanged();}
    private List<CallEndpoint> endpoints=Collections.emptyList();
    private boolean endpointsKnown=false, muteKnown=false, muted=false;
    private CallEndpoint endpoint;
    int pendingRoute=0;
    private long routeGeneration=0;
    private Call pendingCall;
    private final android.os.Handler routeHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    void audioChanged(){if(uiChanged!=null)try{uiChanged.run();}catch(RuntimeException e){trace("UI exception "+e.getClass().getSimpleName());android.util.Log.w("AtomicCalls","Call UI refresh failed",e);}}
    @android.annotation.TargetApi(34)
    @Override public void onAvailableCallEndpointsChanged(List<CallEndpoint> list){super.onAvailableCallEndpointsChanged(list);endpoints=new ArrayList<>(list);endpointsKnown=true;audioChanged();}
    @android.annotation.TargetApi(34)
    @Override public void onCallEndpointChanged(CallEndpoint value){super.onCallEndpointChanged(value);endpoint=value;if(pendingRoute!=0&&route()==pendingRoute)clearPending();audioChanged();}
    @android.annotation.TargetApi(34)
    @Override public void onMuteStateChanged(boolean value){super.onMuteStateChanged(value);muted=value;muteKnown=true;audioChanged();}
    @android.annotation.TargetApi(34)
    private int endpointRoute(CallEndpoint value){
        if(value==null)return 0;
        switch(value.getEndpointType()){
            case CallEndpoint.TYPE_EARPIECE:return CallAudioState.ROUTE_EARPIECE;
            case CallEndpoint.TYPE_SPEAKER:return CallAudioState.ROUTE_SPEAKER;
            case CallEndpoint.TYPE_BLUETOOTH:return CallAudioState.ROUTE_BLUETOOTH;
            case CallEndpoint.TYPE_WIRED_HEADSET:return CallAudioState.ROUTE_WIRED_HEADSET;
            default:return 0;
        }
    }
    int route(){if(Build.VERSION.SDK_INT>=34&&endpoint!=null)return endpointRoute(endpoint);CallAudioState a=getCallAudioState();return a==null?0:a.getRoute();}
    int routeMask(){if(Build.VERSION.SDK_INT>=34&&endpointsKnown){int mask=0;for(CallEndpoint e:endpoints)mask|=endpointRoute(e);return mask;}CallAudioState a=getCallAudioState();return a==null?0:a.getSupportedRouteMask();}
    boolean isMicMuted(){if(Build.VERSION.SDK_INT>=34&&muteKnown)return muted;CallAudioState a=getCallAudioState();return a!=null&&a.isMuted();}
    boolean hasAudio(){return routeMask()!=0||getCallAudioState()!=null;}
    void clearPending(){routeGeneration++;pendingRoute=0;pendingCall=null;routeHandler.removeCallbacksAndMessages(null);}
    void routeFailed(long token){if(token!=routeGeneration)return;clearPending();audioChanged();if(uiChanged!=null)android.widget.Toast.makeText(this,Ui.t("Changement audio non confirmé par Android. Réessayez.","Audio change not confirmed by Android. Try again."),android.widget.Toast.LENGTH_SHORT).show();}
    boolean canChangeRoute(Call call){if(call==null||current()!=call)return false;int state=call.getState();return state==Call.STATE_ACTIVE||state==Call.STATE_DIALING||state==Call.STATE_CONNECTING;}
    void cycleAudio(Call call){
        if(!canChangeRoute(call)||pendingRoute!=0)return;
        int target=AudioCycle.next(route(),routeMask());
        if(target==0||target==route())return;
        pendingRoute=target;pendingCall=call;long token=++routeGeneration;audioChanged();
        routeHandler.postDelayed(()->{if(token!=routeGeneration)return;if(route()==target){clearPending();audioChanged();}else routeFailed(token);},6000);
        try{
            if(Build.VERSION.SDK_INT>=34&&endpointsKnown){requestModern(target,token);}
            else setAudioRoute(target);
        }catch(RuntimeException e){routeFailed(token);}
    }
    @android.annotation.TargetApi(34)
    private void requestModern(int target,long token){
        CallEndpoint choice=null;for(CallEndpoint e:endpoints)if(endpointRoute(e)==target){choice=e;break;}
        if(choice==null){routeFailed(token);return;}
        requestCallEndpointChange(choice,getMainExecutor(),new android.os.OutcomeReceiver<Void,CallEndpointException>(){
            @Override public void onResult(Void ignored){if(token==routeGeneration&&route()==target){clearPending();audioChanged();}}
            @Override public void onError(CallEndpointException error){routeFailed(token);}
        });
    }
    Call current(){for(Call c:calls)if(c.getState()==Call.STATE_RINGING)return c;for(Call c:calls)if(c.getState()==Call.STATE_ACTIVE)return c;for(Call c:calls)if(c.getState()!=Call.STATE_DISCONNECTED)return c;return null;}
    void refresh(){refresh(true);}
    void refresh(boolean launch){
        if(pendingCall!=null&&!canChangeRoute(pendingCall))clearPending();
        NotificationManager nm=getSystemService(NotificationManager.class);Call c=current();
        if(c==null){notifiedRinging=null;nm.cancel(10);nm.cancel(12);audioChanged();return;}
        boolean ring=c.getState()==Call.STATE_RINGING;
        if(ring)beginTrace(c);else notifiedRinging=null;
        nm.cancel(ring?12:10);
        if(canNotify(this)){
            try{
                PendingIntent pi=screenPendingIntent(ring);
                boolean update=ring&&notifiedRinging==c;
                if(update){boolean exists=false;for(android.service.notification.StatusBarNotification n:nm.getActiveNotifications())if(n.getId()==10){exists=true;break;}update=exists;}
                Notification notification=ring?incomingNotification(c,pi,update):new Notification.Builder(this,ONGOING)
                    .setSmallIcon(R.drawable.ic_call_notification).setContentTitle(Ui.t("Appel en cours","Call in progress"))
                    .setContentText(callerLabel(c)).setContentIntent(pi).setCategory(Notification.CATEGORY_CALL)
                    .setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setOnlyAlertOnce(true).build();
                nm.notify(ring?10:12,notification);
                if(ring&&!update){notifiedRinging=c;trace("incoming notification submitted");}
            }catch(RuntimeException e){if(ring)trace("notification exception "+e.getClass().getSimpleName());android.util.Log.w("AtomicCalls","Call notification unavailable",e);}
        }
        // Notification delivery must not depend on activity rendering.
        audioChanged();
        if(ring&&launch)lockedFallback(c);
        else if(launch&&!ring&&uiChanged==null&&c.getState()!=Call.STATE_DISCONNECTING)openCallScreen();
    }
    @Override public void onDestroy(){destroyed=true;if(screenReceiverRegistered){unregisterReceiver(screenReceiver);screenReceiverRegistered=false;}unlockAttempts.clear();pendingAnswerVibration.clear();incomingHandler.removeCallbacksAndMessages(null);actionTokens.clear();wakeAttempts.clear();for(Call c:new ArrayList<>(contactResults.keySet()))forgetContact(c);contactWorker.shutdownNow();contactHandler.removeCallbacksAndMessages(null);clearPending();for(Map.Entry<Call,Call.Callback> e:callbacks.entrySet())e.getKey().unregisterCallback(e.getValue());callbacks.clear();calls.clear();getSystemService(NotificationManager.class).cancel(10);getSystemService(NotificationManager.class).cancel(12);if(instance==this)instance=null;if(uiChanged!=null)uiChanged.run();super.onDestroy();}
}