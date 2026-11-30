package com.jbatomic.phone;
import android.telecom.Call;
import android.telecom.CallScreeningService;
import android.content.SharedPreferences;
import java.util.Collections;
public class AtomicScreeningService extends CallScreeningService {
    @Override public void onScreenCall(Call.Details details) {
        if(details.getCallDirection()!=Call.Details.DIRECTION_INCOMING) return;
        boolean block=false;
        try {
            SharedPreferences p=getSharedPreferences("shield",MODE_PRIVATE);
            if(p.getBoolean("enabled",false) && details.getHandle()!=null && "tel".equals(details.getHandle().getScheme())){
                String n=ShieldRules.normalize(details.getHandle().getSchemeSpecificPart());
                if(!p.getStringSet("trusted",Collections.emptySet()).contains(n))
                    block=ShieldRules.blocked(n,p.getStringSet("blocked",Collections.emptySet()),p.getBoolean("prefixes",false));
            }
        } catch(RuntimeException ignored) { block=false; }
        respondToCall(details,new CallResponse.Builder().setDisallowCall(block).setRejectCall(block).setSkipCallLog(false).setSkipNotification(false).build());
        if(block){SharedPreferences p=getSharedPreferences("shield",MODE_PRIVATE);p.edit().putInt("count",p.getInt("count",0)+1).apply();}
    }
}