package com.jbatomic.phone;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telecom.PhoneAccount;
import android.telecom.PhoneAccountHandle;
import android.telecom.TelecomManager;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;

/** Resolve the actual recorded phone account, without guessing from caller number or list order. */
final class HistoryLine {
    final int slot;
    final boolean embedded,verifiedSubscription;
    final String label;
    HistoryLine(int slot,boolean embedded,boolean verifiedSubscription,String label){
        this.slot=slot;this.embedded=embedded;this.verifiedSubscription=verifiedSubscription;this.label=label==null?"":label;
    }
    String full(){
        String name=verifiedSubscription?(embedded?"eSIM":"SIM")+(slot>=0?" "+(slot+1):""):Ui.t("Ligne","Line");
        return label.isEmpty()?name:name+" · "+label;
    }
    static HistoryLine resolve(Context c,String component,String id){
        if(component==null||id==null||component.isEmpty()||id.isEmpty())return null;
        ComponentName cn=ComponentName.unflattenFromString(component);
        if(cn==null)return null;
        if(c.checkSelfPermission(Manifest.permission.READ_PHONE_STATE)!=PackageManager.PERMISSION_GRANTED)return null;
        PhoneAccountHandle h=new PhoneAccountHandle(cn,id);
        String label="";
        try{
            TelecomManager tm=c.getSystemService(TelecomManager.class);
            PhoneAccount account=tm==null?null:tm.getPhoneAccount(h);
            if(account==null||!account.hasCapabilities(PhoneAccount.CAPABILITY_SIM_SUBSCRIPTION))return null;
            if(account.getLabel()!=null)label=account.getLabel().toString();
            if(Build.VERSION.SDK_INT>=30){
                TelephonyManager telephony=c.getSystemService(TelephonyManager.class);
                SubscriptionManager subscriptions=c.getSystemService(SubscriptionManager.class);
                if(telephony!=null&&subscriptions!=null){
                    int subId=telephony.getSubscriptionId(h);
                    if(SubscriptionManager.isValidSubscriptionId(subId)){
                        SubscriptionInfo sub=subscriptions.getActiveSubscriptionInfo(subId);
                        if(sub!=null){
                            if(label.isEmpty()&&sub.getDisplayName()!=null)label=sub.getDisplayName().toString();
                            return new HistoryLine(sub.getSimSlotIndex(),sub.isEmbedded(),true,label);
                        }
                    }
                }
            }
        }catch(SecurityException ignored){}
        catch(RuntimeException ignored){}
        // Older firmware, inactive SIM or denied subscription lookup: never invent slot or eSIM status.
        return label.isEmpty()?null:new HistoryLine(-1,false,false,label);
    }
}
