package com.jbatomic.phone;

/** Pure display priority; restricted calls never expose an address or a cached name. */
final class CallerNames {
    static String clean(String s){return s==null?"":s.trim();}
    static String choose(boolean allowed,String number,String contact,String directory,String network,String unknown){
        if(!allowed)return unknown;
        String n=clean(number);
        for(String candidate:new String[]{contact,directory,network}){
            String value=clean(candidate);
            if(value.isEmpty())continue;
            String normalized=ShieldRules.normalize(value);
            if(!normalized.isEmpty()&&normalized.equals(ShieldRules.normalize(n)))continue;
            return value;
        }
        return n.isEmpty()?unknown:n;
    }
}
