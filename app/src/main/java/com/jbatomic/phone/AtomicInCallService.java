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
    static final String CHANNEL="atomic_calls";
    @Override public void onCreate(){super.onCreate();instance=this;NotificationChannel channel=new NotificationChannel(CHANNEL,"ATOMIC Phone calls",NotificationManager.IMPORTANCE_HIGH);channel.setSound(null,null);channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);getSystemService(NotificationManager.class).createNotificationChannel(channel);}
    @Override public void onCallAdded(Call c){super.onCallAdded(c);calls.add(c);Call.Callback cb=new Call.Callback(){@Override public void onStateChanged(Call call,int state){refresh();}@Override public void onDetailsChanged(Call call,Call.Details d){refresh();}};callbacks.put(c,cb);c.registerCallback(cb);refresh();}
    @Override public void onCallRemoved(Call c){Call.Callback cb=callbacks.remove(c);if(cb!=null)c.unregisterCallback(cb);calls.remove(c);refresh();super.onCallRemoved(c);}
    @Override public void onCallAudioStateChanged(CallAudioState state){super.onCallAudioStateChanged(state);if(uiChanged!=null)uiChanged.run();}
    Call current(){for(Call c:calls)if(c.getState()==Call.STATE_RINGING)return c;for(Call c:calls)if(c.getState()==Call.STATE_ACTIVE)return c;for(Call c:calls)if(c.getState()!=Call.STATE_DISCONNECTED)return c;return null;}
    void refresh(){
        if(uiChanged!=null)uiChanged.run();
        NotificationManager nm=getSystemService(NotificationManager.class);Call c=current();if(c==null){nm.cancel(10);return;}
        boolean ring=c.getState()==Call.STATE_RINGING;
        Intent i=new Intent(this,CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi=PendingIntent.getActivity(this,10,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_call_notification).setContentTitle(ring?Ui.t("Appel entrant","Incoming call"):Ui.t("Appel en cours","Call in progress")).setContentText(Ui.t("Ouvrir ATOMIC Phone","Open ATOMIC Phone")).setContentIntent(pi).setCategory(Notification.CATEGORY_CALL).setVisibility(Notification.VISIBILITY_PRIVATE).setOngoing(true);
        if(ring)b.setFullScreenIntent(pi,true);
        try{nm.notify(10,b.build());}catch(SecurityException ignored){}
        if(!ring&&uiChanged==null){try{startActivity(i);}catch(RuntimeException ignored){}}
    }
    @Override public void onDestroy(){for(Map.Entry<Call,Call.Callback> e:callbacks.entrySet())e.getKey().unregisterCallback(e.getValue());callbacks.clear();calls.clear();getSystemService(NotificationManager.class).cancel(10);if(instance==this)instance=null;if(uiChanged!=null)uiChanged.run();super.onDestroy();}
}