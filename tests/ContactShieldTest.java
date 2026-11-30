package com.jbatomic.phone;
import java.util.*;
public final class ContactShieldTest {
    static void check(boolean b,String m){if(!b)throw new AssertionError(m);}
    static ShieldRules.Decision decide(String n,boolean pub,Set<String> trusted,Set<String> blocked,Boolean known,boolean silence,boolean unknown){
        return ShieldRules.decide(n,trusted,blocked,pub,true,true,Set.of("012345"),silence,unknown,known);
    }
    public static void main(String[] args){
        Set<String> none=Set.of(),block=Set.of("0162123456");
        check(decide("0162123456",false,none,block,true,true,false).action==1,"explicit");
        check(decide("0162123456",false,block,block,false,false,true).action==0,"trusted");
        check(decide("0162123456",true,none,block,false,false,true).action==0,"public");
        check(decide("0162123456",false,none,none,true,false,true).action==0,"known");
        check(decide("0162123456",false,none,none,null,false,true).action==0,"fail open");
        check(decide("+33162123456",false,none,none,false,true,false).action==2,"prefix silence");
        check(decide("0123456789",false,none,none,false,false,false).action==1,"custom");
        check(decide("0612345678",false,none,none,false,false,true).action==2,"unknown");
        check(decide("0268812345",false,none,none,false,true,false).action==2,"new prefix");
        check(decide("112",false,none,none,false,false,true).action==0,"short");
        check(ContactBook.identity("Élodie",List.of("+33612345678")).equals(ContactBook.identity("Elodie",List.of("06 12 34 56 78"))),"dedup");
        check(ContactBook.matches("Élodie",List.of("0612345678"),"elodie"),"accent");
        check(ContactBook.matches("Élodie",List.of("+33612345678"),"061234"),"number");
        check(!ContactBook.identity("Alex",List.of("0612345678")).equals(ContactBook.identity("Alex",List.of("0612345679"))),"distinct people");
        System.out.println("ContactShield tests passed");
    }
}
