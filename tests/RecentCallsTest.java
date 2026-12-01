package com.jbatomic.phone;
import java.time.*;
import java.util.*;
public final class RecentCallsTest {
    static final ZoneId Z=ZoneId.of("Europe/Paris");
    static final long NOW=ZonedDateTime.of(2026,11,30,18,0,0,0,Z).toInstant().toEpochMilli();
    static RecentCalls.Entry e(String n,int type,long date,String account){return new RecentCalls.Entry(n,"Test",account,date,12,type,false,false);}
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    public static void main(String[] args){
        List<RecentCalls.Entry> data=Arrays.asList(e("+33612345678",2,NOW,"1"),e("0612345678",2,NOW-60000,"1"),e("0612345678",3,NOW-120000,"1"),e("0612345678",2,NOW-180000,"2"),e("",3,NOW-240000,"1"),e("",3,NOW-300000,"1"),e("0612345678",2,NOW-86400000,"1"));
        List<RecentCalls.Group> all=RecentCalls.groups(data,0,"",Z);
        check(all.size()==6,"adjacency and private calls");check(all.get(0).calls.size()==2,"normalized duplicate");
        check(RecentCalls.groups(data,RecentCalls.MISSED,"",Z).size()==3,"missed filter");
        check(RecentCalls.groups(data,RecentCalls.OUTGOING,"061234",Z).size()==3,"search");
        check(RecentCalls.groups(data,0,"unknown",Z).isEmpty(),"empty search");
        check(!all.get(0).day.equals(all.get(5).day),"day boundary");
        check(RecentCalls.groups(Arrays.asList(e("0612345678",2,NOW,"1"),e("0612345678",2,NOW-86400000,"1")),0,"",Z).size()==2,"never group different days");
        check(RecentCalls.groups(Arrays.asList(e("0612345678",2,NOW,"1"),e("0612345678",2,NOW-1000,"2")),0,"",Z).size()==2,"never group different accounts");
        List<RecentCalls.Entry> details=RecentCalls.details(data,all.get(0),true);
        check(details.size()==5,"all matching numbers including other days and SIMs");
        check(details.get(0).date==NOW&&details.get(4).date==NOW-86400000,"chronological details");
        check(RecentCalls.details(data,all.get(0),false).size()==2,"selected group only");
        check(RecentCalls.details(data,all.get(3),true).size()==1,"private calls never merged");
        check(RecentCalls.fullDate(details.get(0),Z,Locale.FRANCE).equals("lundi 30 novembre 2026"),"absolute French date");
        RecentCalls.Entry midnight=e("0612345678",3,Instant.parse("2026-11-30T23:30:00Z").toEpochMilli(),"1");
        check(RecentCalls.fullDate(midnight,Z,Locale.FRANCE).equals("mardi 1 décembre 2026"),"local midnight date");
        check(RecentCalls.fullDate(midnight,ZoneId.of("UTC"),Locale.FRANCE).equals("lundi 30 novembre 2026"),"UTC date");
        System.out.println("RecentCalls tests passed");
    }
}
