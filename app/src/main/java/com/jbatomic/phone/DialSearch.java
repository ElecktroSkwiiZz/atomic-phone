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
    static boolean matches(String query,String phoneDigits,String nameDigits){
        return query.length()>=2&&(phoneDigits.contains(query)||nameDigits.startsWith(query));
    }
}