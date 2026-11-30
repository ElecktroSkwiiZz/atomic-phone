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
        android.net.Uri uri=c.getDetails().getHandle();
        String n=uri!=null&&"tel".equals(uri.getScheme())?uri.getSchemeSpecificPart():null;
        if(c.getDetails().getHandlePresentation()!=TelecomManager.PRESENTATION_ALLOWED)n=null;
        String publicName=Advanced.lookup(this,n);
        if(publicName!=null)return publicName+" • "+Ui.t("numéro répertorié","listed number");
        CharSequence display=c.getDetails().getCallerDisplayName();
        String name=display!=null&&display.length()>0?display.toString():n==null?Ui.t("Numéro inconnu","Unknown number"):n;
        String warning=CallerBadge.notification(this,c);
        return warning.isEmpty()?name:name+" • "+warning;
    }
    void missed(Call c){
        if(!canNotify(this))return;
        Intent intent=new Intent(this,MainActivity.class).putExtra("showRecents",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent open=PendingIntent.getActivity(this,11,intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(this,MISSED).setSmallIcon(R.drawable.ic_call_notification).setContentTitle(Ui.t("Appel manqué","Missed call")).setContentText(callerLabel(c)).setCategory(Notification.CATEGORY_MISSED_CALL).setContentIntent(open).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).build();
        try{getSystemService(NotificationManager.class).notify(11,n);}catch(SecurityException ignored){}
    }
    @Override public void onCreate(){super.onCreate();instance=this;ensureChannels(this);}
    @Override public void onCallAdded(Call c){super.onCallAdded(c);calls.add(c);Call.Callback cb=new Call.Callback(){@Override public void onStateChanged(Call call,int state){refresh();}@Override public void onDetailsChanged(Call call,Call.Details d){refresh();}};callbacks.put(c,cb);c.registerCallback(cb);refresh();}
    @Override public void onCallRemoved(Call c){Call.Callback cb=callbacks.remove(c);if(cb!=null)c.unregisterCallback(cb);calls.remove(c);if(c.getDetails().getDisconnectCause()!=null&&c.getDetails().getDisconnectCause().getCode()==DisconnectCause.MISSED)missed(c);refresh();super.onCallRemoved(c);}
    @Override public void onCallAudioStateChanged(CallAudioState state){super.onCallAudioStateChanged(state);if(pendingRoute!=0&&route()==pendingRoute)clearPending();audioChanged();}
    private List<CallEndpoint> endpoints=Collections.emptyList();
    private boolean endpointsKnown=false, muteKnown=false, muted=false;
    private CallEndpoint endpoint;
    int pendingRoute=0;
    private long routeGeneration=0;
    private Call pendingCall;
    private final android.os.Handler routeHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    void audioChanged(){if(uiChanged!=null)uiChanged.run();}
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
    void refresh(){
        if(pendingCall!=null&&!canChangeRoute(pendingCall))clearPending();
        if(uiChanged!=null)uiChanged.run();
        NotificationManager nm=getSystemService(NotificationManager.class);Call c=current();if(c==null){nm.cancel(10);nm.cancel(12);return;}
        boolean ring=c.getState()==Call.STATE_RINGING;
        nm.cancel(ring?12:10);
        Intent i=new Intent(this,CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi=PendingIntent.getActivity(this,10,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=new Notification.Builder(this,ring?CHANNEL:ONGOING).setSmallIcon(R.drawable.ic_call_notification).setContentTitle(ring?Ui.t("Appel entrant","Incoming call"):Ui.t("Appel en cours","Call in progress")).setContentText(callerLabel(c)).setContentIntent(pi).setCategory(Notification.CATEGORY_CALL).setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true).setOnlyAlertOnce(true);
        if(ring)b.setFullScreenIntent(pi,true);
        if(canNotify(this)){try{nm.notify(ring?10:12,b.build());}catch(SecurityException ignored){}}
        if(!ring&&uiChanged==null){try{startActivity(i);}catch(RuntimeException ignored){}}
    }
    @Override public void onDestroy(){clearPending();for(Map.Entry<Call,Call.Callback> e:callbacks.entrySet())e.getKey().unregisterCallback(e.getValue());callbacks.clear();calls.clear();getSystemService(NotificationManager.class).cancel(10);getSystemService(NotificationManager.class).cancel(12);if(instance==this)instance=null;if(uiChanged!=null)uiChanged.run();super.onDestroy();}
}