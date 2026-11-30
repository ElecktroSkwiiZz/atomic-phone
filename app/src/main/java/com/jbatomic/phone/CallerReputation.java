package com.jbatomic.phone;
import java.util.Set;

/** Labels are evidence-based local indications, not proof of caller identity or criminal conduct. */
final class CallerReputation {
    enum Kind { NONE, PUBLIC, TRUSTED, BLOCKED, MARKETING_PREFIX, CUSTOM_PREFIX, REPORTED_SPAM, REPORTED_MARKETING, REPORTED_SCAM }
    static Kind classify(String raw,boolean listed,Set<String> trusted,Set<String> blocked,Set<String> custom,String report){
        String n=ShieldRules.normalize(raw);
        if(n.isEmpty())return Kind.NONE;
        if(listed)return Kind.PUBLIC;
        if(n.length()<7)return Kind.NONE;
        if(trusted.contains(n))return Kind.TRUSTED;
        if("scam".equals(report))return Kind.REPORTED_SCAM;
        if("marketing".equals(report))return Kind.REPORTED_MARKETING;
        if("spam".equals(report))return Kind.REPORTED_SPAM;
        if(blocked.contains(n))return Kind.BLOCKED;
        if(ShieldRules.blocked(n,java.util.Collections.emptySet(),true))return Kind.MARKETING_PREFIX;
        for(String p:custom)if(ShieldRules.validPrefix(p)&&n.startsWith(p))return Kind.CUSTOM_PREFIX;
        return Kind.NONE;
    }
}
