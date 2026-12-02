package com.jbatomic.phone;
import android.Manifest;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.ContactsContract;
import android.telecom.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Local, fail-open screening with an explicit deadline below Telecom's 5 seconds. */
public class AtomicScreeningService extends CallScreeningService {
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    @Override public void onScreenCall(Call.Details details){
        if(details.getCallDirection()!=Call.Details.DIRECTION_INCOMING)return;
        AtomicBoolean done=new AtomicBoolean();
        CancellationSignal signal=new CancellationSignal();
        Runnable timeout=()->{finish(details,new ShieldRules.Decision(ShieldRules.ALLOW,""),done);signal.cancel();};
        main.postDelayed(timeout,3000);
        try{
            worker.execute(()->{
                ShieldRules.Decision decision=new ShieldRules.Decision(ShieldRules.ALLOW,"");
                try{
                    SharedPreferences p=getSharedPreferences("shield",MODE_PRIVATE);
                    Uri handle=details.getHandle();
                    if(p.getBoolean("enabled",false)&&handle!=null&&"tel".equals(handle.getScheme())){
                        String raw=handle.getSchemeSpecificPart(),n=ShieldRules.normalize(raw);
                        Set<String> trusted=p.getStringSet("trusted",Collections.emptySet()),blocked=p.getStringSet("blocked",Collections.emptySet()),custom=p.getStringSet("custom_prefixes",Collections.emptySet());
                        Set<String> ranges=p.getStringSet("blocked_ranges",Collections.emptySet());
                        boolean protectedNumber=PublicNumbers.lookup(raw)!=null||android.telephony.PhoneNumberUtils.isEmergencyNumber(raw);
                        boolean prefixes=p.getBoolean("prefixes",false),unknown=p.getBoolean("unknown_silence",false);
                        Boolean contact=null;
                        if(!protectedNumber&&!trusted.contains(n)&&!blocked.contains(n)&&(prefixes||unknown||!custom.isEmpty()||!ranges.isEmpty()))contact=known(raw,signal);
                        decision=ShieldRules.decide(raw,trusted,blocked,protectedNumber,true,prefixes,custom,p.getBoolean("auto_silence",true),unknown,contact,ranges);
                    }
                }catch(RuntimeException ignored){}
                final ShieldRules.Decision result=decision;
                main.post(()->{main.removeCallbacks(timeout);finish(details,result,done);});
            });
        }catch(RejectedExecutionException e){main.removeCallbacks(timeout);finish(details,new ShieldRules.Decision(ShieldRules.ALLOW,""),done);}
    }
    private Boolean known(String raw,CancellationSignal signal){
        if(checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return null;
        Uri uri=Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,Uri.encode(raw));
        try(Cursor c=getContentResolver().query(uri,new String[]{ContactsContract.PhoneLookup._ID},null,null,null,signal)){
            return c==null?null:c.moveToFirst();
        }catch(RuntimeException e){return null;}
    }
    private void finish(Call.Details details,ShieldRules.Decision d,AtomicBoolean done){
        if(!done.compareAndSet(false,true))return;
        boolean reject=d.action==ShieldRules.REJECT,silence=d.action==ShieldRules.SILENCE;
        // Recheck the master switch at response time.
        SharedPreferences p=getSharedPreferences("shield",MODE_PRIVATE);
        if(!p.getBoolean("enabled",false)){reject=false;silence=false;}
        if("range".equals(d.reason)){
            Uri handle=details.getHandle();String n=handle==null?"":ShieldRules.normalize(handle.getSchemeSpecificPart());
            if(!ShieldRanges.matches(n,p.getStringSet("blocked_ranges",Collections.emptySet()))||p.getStringSet("trusted",Collections.emptySet()).contains(n)){reject=false;silence=false;}
        }
        try{
            respondToCall(details,new CallResponse.Builder().setDisallowCall(reject).setRejectCall(reject).setSilenceCall(silence).setSkipCallLog(false).setSkipNotification(false).build());
            if(reject||silence){String key=reject?"count":"silenced_count";p.edit().putInt(key,p.getInt(key,0)+1).putString("last_reason",d.reason).putLong("last_time",System.currentTimeMillis()).apply();}
        }catch(RuntimeException e){android.util.Log.w("AtomicShield","Screening response failed",e);}
    }
    @Override public void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
