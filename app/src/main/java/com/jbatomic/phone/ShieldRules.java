package com.jbatomic.phone;
import java.util.Set;
public final class ShieldRules {
    private ShieldRules() {}
    private static final String[] PREFIXES={"0162","0163","0270","0271","0377","0378","0424","0425","0568","0569","0948","0949","02688","02689","05987","05988","05989","09475","09476","09477","09478","09479"};
    public static String normalize(String s) {
        if(s==null) return "";
        String n=s.trim().replaceAll("[ .()\\-]","");
        if(n.startsWith("0033")) n="0"+n.substring(4);
        else if(n.startsWith("+33")) n="0"+n.substring(3);
        return n.matches("\\+?[0-9]+")?n:"";
    }
    static final int ALLOW=0, REJECT=1, SILENCE=2;
    static final class Decision {
        final int action;final String reason;
        Decision(int action,String reason){this.action=action;this.reason=reason;}
    }
    static boolean validPrefix(String n){return n!=null&&n.matches("\\+?[0-9]{4,10}");}
    static Decision decide(String raw,Set<String> trusted,Set<String> blacklist,boolean publicNumber,boolean enabled,boolean automaticPrefixes,Set<String> custom,boolean autoSilence,boolean unknownSilence,Boolean knownContact){
        return decide(raw,trusted,blacklist,publicNumber,enabled,automaticPrefixes,custom,autoSilence,unknownSilence,knownContact,java.util.Collections.emptySet());
    }
    static Decision decide(String raw,Set<String> trusted,Set<String> blacklist,boolean publicNumber,boolean enabled,boolean automaticPrefixes,Set<String> custom,boolean autoSilence,boolean unknownSilence,Boolean knownContact,Set<String> ranges){
        String n=normalize(raw);
        if(!enabled||n.length()<7||publicNumber||trusted.contains(n))return new Decision(ALLOW,"");
        if(blacklist.contains(n))return new Decision(REJECT,"blacklist");
        // Unknown lookup state must never trigger automatic intervention.
        if(!Boolean.FALSE.equals(knownContact))return new Decision(ALLOW,"");
        if(ShieldRanges.matches(n,ranges))return new Decision(REJECT,"range");
        boolean prefix=blocked(n,java.util.Collections.emptySet(),automaticPrefixes);
        if(!prefix)for(String p:custom)if(validPrefix(p)&&n.startsWith(p)){prefix=true;break;}
        if(prefix)return new Decision(autoSilence?SILENCE:REJECT,"prefix");
        return unknownSilence?new Decision(SILENCE,"unknown"):new Decision(ALLOW,"");
    }
    public static boolean blocked(String raw, Set<String> entries, boolean prefixes) {
        String n=normalize(raw);
        if(n.isEmpty() || n.length()<7) return false;
        if(entries.contains(n)) return true;
        if(prefixes && n.matches("0[0-9]{9}")) for(String p:PREFIXES) if(n.startsWith(p)) return true;
        return false;
    }
}