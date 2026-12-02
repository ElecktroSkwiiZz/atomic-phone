package com.jbatomic.phone;
import java.util.Set;
public final class ShieldRangesTest {
    static void check(boolean ok){if(!ok)throw new AssertionError("range check");}
    static ShieldRules.Decision decide(String n,Set<String> trusted,Set<String> explicit,boolean pub,boolean enabled,Boolean contact,Set<String> ranges){
        return ShieldRules.decide(n,trusted,explicit,pub,enabled,false,Set.of(),true,false,contact,ranges);
    }
    public static void main(String[] args){
        ShieldRanges r=ShieldRanges.between("+33 1 62 00 00 30","0033162000010");
        check(r!=null&&r.size()==21&&r.first.equals("0162000010")&&r.last.equals("0162000030"));
        Set<String> rules=Set.of(r.key());
        check(r.contains("0162000010")&&r.contains("0162000030")&&r.contains("+33162000020"));
        check(!r.contains("0162000009")&&!r.contains("0162000031")&&!r.contains("112")&&!r.contains("01620000200"));
        check(ShieldRanges.between("0162000010","0262000030")==null);
        check(ShieldRanges.between("0162000010","0162000010")==null);
        check(ShieldRanges.between("0162000000","0162001000")==null);
        check(ShieldRanges.between("0162000000","0162000999").size()==1000);
        check(ShieldRanges.parse("0162000030:0162000010")==null);
        check(!ShieldRanges.matches("0162000020",Set.of("garbage")));
        check(decide("0162000020",Set.of(),Set.of(),false,true,false,rules).action==ShieldRules.REJECT);
        check(decide("0162000020",Set.of(),Set.of(),false,true,true,rules).action==ShieldRules.ALLOW);
        check(decide("0162000020",Set.of(),Set.of(),false,true,null,rules).action==ShieldRules.ALLOW);
        check(decide("0162000020",Set.of("0162000020"),Set.of(),false,true,false,rules).action==ShieldRules.ALLOW);
        check(decide("0162000020",Set.of(),Set.of(),true,true,false,rules).action==ShieldRules.ALLOW);
        check(decide("0162000020",Set.of(),Set.of(),false,false,false,rules).action==ShieldRules.ALLOW);
        check(decide("0162000020",Set.of(),Set.of("0162000020"),false,true,true,rules).reason.equals("blacklist"));
        check(decide("0162000031",Set.of(),Set.of(),false,true,false,rules).action==ShieldRules.ALLOW);
        Set<String> suspects=Set.of("0162000010","0162000030","0162000015","0162000500");
        check(ShieldRanges.suggest("0162000010",suspects,Set.of(),Set.of()).last.equals("0162000015"));
        check(ShieldRanges.suggest("0162000010",suspects,Set.of("0162000015"),Set.of()).last.equals("0162000030"));
        check(ShieldRanges.suggest("0162000010",suspects,Set.of(),rules)==null);
        check(ShieldRanges.suggest("0162000010",suspects,Set.of("0162000010"),Set.of())==null);
        check(ShieldRanges.suggest("0162000010",Set.of("0162000010","0162000500"),Set.of(),Set.of())==null);
        check(ShieldRanges.suspiciousReport("spam")&&ShieldRanges.suspiciousReport("marketing")&&ShieldRanges.suspiciousReport("scam")&&!ShieldRanges.suspiciousReport(""));
        System.out.println("ShieldRanges boundary, suggestion and safety tests passed");
    }
}
