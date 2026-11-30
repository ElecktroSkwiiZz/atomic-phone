package com.jbatomic.phone;
import java.text.Normalizer;
import java.util.Locale;
final class DialSearch {
    static String digits(String raw){return raw==null?"":raw.replaceAll("[^0-9]","");}
    static String t9(String name){
        if(name==null)return "";
        String letters=Normalizer.normalize(name,Normalizer.Form.NFD).replaceAll("\\p{M}","").toUpperCase(Locale.ROOT);
        StringBuilder out=new StringBuilder();String[] groups={"ABC","DEF","GHI","JKL","MNO","PQRS","TUV","WXYZ"};
        for(int i=0;i<letters.length();i++){char ch=letters.charAt(i);for(int g=0;g<groups.length;g++)if(groups[g].indexOf(ch)>=0){out.append(g+2);break;}}
        return out.toString();
    }
    // Canonical identity for French national and international number formats.
    static String identity(String raw){
        String n=digits(raw);
        if(n.startsWith("0033")&&n.length()==13)return "0"+n.substring(4);
        if(n.startsWith("33")&&n.length()==11)return "0"+n.substring(2);
        return n;
    }
    static boolean matchesEither(String query,String phoneDigits,String identity,String nameDigits){
        return matches(query,phoneDigits,nameDigits)||matches(query,identity,nameDigits)
            ||(identity.startsWith("0")&&identity.length()==10&&(query.startsWith("33")||query.startsWith("0033"))
                &&matches(query,(query.startsWith("0033")?"0033":"33")+identity.substring(1),nameDigits));
    }
    static boolean matches(String query,String phoneDigits,String nameDigits){
        return query.length()>=2&&(phoneDigits.contains(query)||nameDigits.startsWith(query));
    }
}