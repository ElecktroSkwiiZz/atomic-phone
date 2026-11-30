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
        System.out.println("RecentCalls tests passed");
    }
}
