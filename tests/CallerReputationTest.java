package com.jbatomic.phone;
import java.util.Set;
public final class CallerReputationTest {
    static final Set<String> EMPTY=Set.of();
    static void check(CallerReputation.Kind want,String n,boolean pub,Set<String> trusted,Set<String> blocked,Set<String> custom,String report){
        if(CallerReputation.classify(n,pub,trusted,blocked,custom,report)!=want)throw new AssertionError(want);
    }
    public static void main(String[] args){
        check(CallerReputation.Kind.MARKETING_PREFIX,"+33162123456",false,EMPTY,EMPTY,EMPTY,"");
        check(CallerReputation.Kind.NONE,"0612345678",false,EMPTY,EMPTY,EMPTY,"");
        check(CallerReputation.Kind.REPORTED_SCAM,"0612345678",false,EMPTY,EMPTY,EMPTY,"scam");
        check(CallerReputation.Kind.REPORTED_MARKETING,"0612345678",false,EMPTY,EMPTY,EMPTY,"marketing");
        check(CallerReputation.Kind.REPORTED_SPAM,"0612345678",false,EMPTY,EMPTY,EMPTY,"spam");
        check(CallerReputation.Kind.TRUSTED,"0162123456",false,Set.of("0162123456"),EMPTY,EMPTY,"scam");
        check(CallerReputation.Kind.PUBLIC,"3646",true,EMPTY,EMPTY,EMPTY,"");
        check(CallerReputation.Kind.NONE,"112",false,EMPTY,EMPTY,EMPTY,"spam");
        check(CallerReputation.Kind.BLOCKED,"0612345678",false,EMPTY,Set.of("0612345678"),EMPTY,"");
        check(CallerReputation.Kind.CUSTOM_PREFIX,"0612345678",false,EMPTY,EMPTY,Set.of("0612"),"");
        check(CallerReputation.Kind.NONE,"",false,EMPTY,EMPTY,EMPTY,"scam");
        System.out.println("11 caller reputation checks passed");
    }
}
