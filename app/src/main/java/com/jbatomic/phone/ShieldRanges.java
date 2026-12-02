package com.jbatomic.phone;

import java.util.Set;

/** Inclusive French national-number intervals, deliberately bounded to avoid broad accidental blocks. */
final class ShieldRanges {
    static final int MAX_SIZE=1000, MAX_RULES=100, SUGGEST_SIZE=100;
    final String first,last;
    private ShieldRanges(String first,String last){this.first=first;this.last=last;}
    static boolean validNumber(String n){return n!=null&&n.matches("0[1-9][0-9]{8}");}
    static ShieldRanges between(String rawA,String rawB){
        String a=ShieldRules.normalize(rawA),b=ShieldRules.normalize(rawB);
        if(!validNumber(a)||!validNumber(b)||a.equals(b)||!a.substring(0,4).equals(b.substring(0,4)))return null;
        String first=a.compareTo(b)<0?a:b,last=a.compareTo(b)<0?b:a;
        if(Long.parseLong(last)-Long.parseLong(first)+1>MAX_SIZE)return null;
        return new ShieldRanges(first,last);
    }
    static ShieldRanges parse(String encoded){
        if(encoded==null||!encoded.matches("0[1-9][0-9]{8}:0[1-9][0-9]{8}"))return null;
        String[] parts=encoded.split(":");ShieldRanges r=between(parts[0],parts[1]);
        return r!=null&&r.key().equals(encoded)?r:null;
    }
    String key(){return first+":"+last;}
    int size(){return (int)(Long.parseLong(last)-Long.parseLong(first)+1);}
    boolean contains(String raw){String n=ShieldRules.normalize(raw);return validNumber(n)&&n.compareTo(first)>=0&&n.compareTo(last)<=0;}
    static boolean matches(String raw,Set<String> ranges){
        for(String key:ranges){ShieldRanges r=parse(key);if(r!=null&&r.contains(raw))return true;}return false;
    }
    static boolean covered(ShieldRanges candidate,Set<String> ranges){
        for(String key:ranges){ShieldRanges r=parse(key);if(r!=null&&r.contains(candidate.first)&&r.contains(candidate.last))return true;}return false;
    }
    static boolean suspiciousReport(Object report){return "spam".equals(report)||"scam".equals(report)||"marketing".equals(report);}
    static ShieldRanges suggest(String raw,Set<String> suspicious,Set<String> trusted,Set<String> existing){
        String n=ShieldRules.normalize(raw);
        if(!validNumber(n)||trusted.contains(n)||!suspicious.contains(n))return null;
        ShieldRanges best=null;
        for(String other:suspicious){
            if(trusted.contains(other)||!validNumber(other)||!n.substring(0,6).equals(other.substring(0,6)))continue;
            ShieldRanges r=between(n,other);
            if(r==null||r.size()>SUGGEST_SIZE||covered(r,existing))continue;
            if(best==null||r.size()<best.size()||(r.size()==best.size()&&r.first.compareTo(best.first)<0))best=r;
        }
        return best;
    }
}
