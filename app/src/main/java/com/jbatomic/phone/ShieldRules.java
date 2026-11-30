package com.jbatomic.phone;
import java.util.Set;
public final class ShieldRules {
    private ShieldRules() {}
    private static final String[] PREFIXES={"0162","0163","0270","0271","0377","0378","0424","0425","0568","0569","0948","0949"};
    public static String normalize(String s) {
        if(s==null) return "";
        String n=s.trim().replaceAll("[ .()\\-]","");
        if(n.startsWith("0033")) n="0"+n.substring(4);
        else if(n.startsWith("+33")) n="0"+n.substring(3);
        return n.matches("\\+?[0-9]+")?n:"";
    }
    public static boolean blocked(String raw, Set<String> entries, boolean prefixes) {
        String n=normalize(raw);
        if(n.isEmpty() || n.length()<7) return false;
        if(entries.contains(n)) return true;
        if(prefixes && n.matches("0[0-9]{9}")) for(String p:PREFIXES) if(n.startsWith(p)) return true;
        return false;
    }
}