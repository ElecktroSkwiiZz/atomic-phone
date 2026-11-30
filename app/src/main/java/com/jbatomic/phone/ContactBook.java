package com.jbatomic.phone;
import java.text.Normalizer;
import java.util.*;
final class ContactBook {
    static String fold(String s){return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFD).replaceAll("\\p{M}+","").toLowerCase(Locale.ROOT);}
    static String numberKey(String raw){String n=ShieldRules.normalize(raw);return n.isEmpty()?raw.trim():n;}
    static String identity(String name,Collection<String> numbers){TreeSet<String> keys=new TreeSet<>();for(String n:numbers)keys.add(numberKey(n));return fold(name).trim()+"\u0001"+String.join("\u0001",keys);}
    static boolean matches(String name,Collection<String> numbers,String query){String q=fold(query).trim();if(q.isEmpty()||fold(name).contains(q))return true;String n=ShieldRules.normalize(q);for(String raw:numbers)if(fold(raw).contains(q)||(!n.isEmpty()&&numberKey(raw).contains(n)))return true;return false;}
}
