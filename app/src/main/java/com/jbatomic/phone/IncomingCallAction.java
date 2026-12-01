package com.jbatomic.phone;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;

/** Explicit immutable notification actions, scoped to one ringing call. */
public final class IncomingCallAction extends BroadcastReceiver {
    static final String ANSWER="com.jbatomic.phone.ANSWER_INCOMING";
    static final String DECLINE="com.jbatomic.phone.DECLINE_INCOMING";
    @Override public void onReceive(Context context,Intent intent){
        if(intent==null)return;
        String action=intent.getAction();
        if(!ANSWER.equals(action)&&!DECLINE.equals(action))return;
        Uri data=intent.getData();
        if(data==null||!"atomic-call".equals(data.getScheme()))return;
        AtomicInCallService service=AtomicInCallService.instance;
        if(service!=null)service.handleIncomingAction(action,data.getHost());
    }
}
