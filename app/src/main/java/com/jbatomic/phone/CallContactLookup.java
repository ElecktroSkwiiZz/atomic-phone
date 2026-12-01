package com.jbatomic.phone;
import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.ContactsContract.PhoneLookup;
import java.util.LinkedHashSet;
import java.util.Set;

final class CallContactLookup {
    static boolean permitted(Context c){return c.checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED;}
    static String lookup(Context c,String raw,CancellationSignal signal){
        if(!permitted(c)||raw==null||raw.isEmpty()||signal.isCanceled())return "";
        Set<String> variants=new LinkedHashSet<>();variants.add(raw);
        String normalized=ShieldRules.normalize(raw);
        if(!normalized.isEmpty())variants.add(normalized);
        if(normalized.matches("0[1-9][0-9]{8}"))variants.add("+33"+normalized.substring(1));
        try{
            for(String value:variants){
                if(signal.isCanceled())return "";
                Uri uri=Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI,Uri.encode(value));
                Set<String> exact=new LinkedHashSet<>(),matched=new LinkedHashSet<>();
                try(Cursor cursor=c.getContentResolver().query(uri,new String[]{PhoneLookup.DISPLAY_NAME,PhoneLookup.NUMBER},null,null,null,signal)){
                    while(cursor!=null&&cursor.moveToNext()){
                        String name=CallerNames.clean(cursor.getString(0)),stored=ShieldRules.normalize(cursor.getString(1));
                        if(name.isEmpty())continue;
                        matched.add(name);if(!normalized.isEmpty()&&normalized.equals(stored))exact.add(name);
                    }
                }
                if(exact.size()==1)return exact.iterator().next();
                if(exact.size()>1)return "";
                if(matched.size()==1)return matched.iterator().next();
                if(matched.size()>1)return "";
            }
        }catch(RuntimeException ignored){}
        return "";
    }
}
