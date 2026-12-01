package com.jbatomic.phone;
import java.util.List;
final class CallStatistics {
    static final class Counts {
        int total,incoming,outgoing,missed,rejected,blocked,other;
        long seconds;
    }
    static Counts count(List<RecentCalls.Entry> entries){
        Counts c=new Counts();
        for(RecentCalls.Entry e:entries){
            c.total++;
            switch(e.type){
                case RecentCalls.TYPE_IN:c.incoming++;c.seconds+=e.duration;break;
                case RecentCalls.TYPE_OUT:c.outgoing++;c.seconds+=e.duration;break;
                case RecentCalls.TYPE_MISSED:c.missed++;break;
                case RecentCalls.TYPE_REJECTED:c.rejected++;break;
                case RecentCalls.TYPE_BLOCKED:c.blocked++;break;
                default:c.other++;
            }
        }
        return c;
    }
}
