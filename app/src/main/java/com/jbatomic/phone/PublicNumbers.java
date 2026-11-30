package com.jbatomic.phone;
import java.util.*;
/** Curated French public contact numbers, not authentication of caller identity. */
final class PublicNumbers {
    private static final Map<String,String> NAMES=new LinkedHashMap<>();
    static {
        add("Assurance Maladie (CPAM)","3646","+333646","0184903646");
        add("CAF","3230","+333230");
        add("France Travail","3949","+333949","0972723949");
        add("France Travail Pro","3995","+333995","0972723995","0177863995");
        add("Assurance retraite","3960","0971103960");
        add("Allô Service Public","3939","0173603939");
        add("France Titres (ANTS)","3400");
        add("Mon espace santé","3422");
        add("Compte professionnel de prévention","3682");
        add("Finances publiques (impôts)","0809401401");
        add("SAMU","15");add("Police secours","17");add("Pompiers","18");
        add("Urgences européennes","112");add("Urgence 114","114");
        add("SAMU social","115");add("Enfance en danger","119");
        add("Secours — numéro de rappel","0800112112");
        add("Prévention du suicide","3114");add("Aide aux victimes","116006");
        add("Enfants disparus","116000");add("Médecins de garde","116117");add("Harcèlement — 3018","3018");
        add("Tabac info service","3989");add("ARIPA (pensions alimentaires)","3238");
    }
    private static void add(String name,String... numbers){for(String n:numbers)NAMES.put(n,name);}
    static String key(String raw){
        if(raw==null)return "";
        String n=raw.trim().replaceAll("[ .()\\-]","");
        if(!n.matches("\\+?[0-9]+"))return "";
        if(n.startsWith("0033"))n="+33"+n.substring(4);
        if(n.startsWith("+33")&&n.length()==12)n="0"+n.substring(3);
        return n;
    }
    static String lookup(String raw){return NAMES.get(key(raw));}
}
