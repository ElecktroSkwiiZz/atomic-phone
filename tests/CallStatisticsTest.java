package com.jbatomic.phone;
import java.util.List;
public final class CallStatisticsTest {
    static RecentCalls.Entry entry(int type,long seconds){return new RecentCalls.Entry("0612345678","","",0,seconds,type,false,false);}
    public static void main(String[] args){
        CallStatistics.Counts c=CallStatistics.count(List.of(entry(1,60),entry(2,120),entry(3,10),entry(5,9),entry(6,0),entry(4,70),entry(1,-5)));
        if(c.total!=7||c.incoming!=2||c.outgoing!=1||c.missed!=1||c.rejected!=1||c.blocked!=1||c.other!=1||c.seconds!=180)throw new AssertionError("counts");
        if(CallStatistics.count(List.of()).total!=0||CallStatistics.count(List.of()).seconds!=0)throw new AssertionError("empty");
        System.out.println("CallStatistics tests passed");
    }
}
