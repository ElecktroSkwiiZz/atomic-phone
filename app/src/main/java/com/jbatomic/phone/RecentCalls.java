package com.jbatomic.phone;

import java.time.*;
import java.util.*;

/** In-memory presentation model. No edits to Android's call log. */
final class RecentCalls {
    static final int ALL=0, MISSED=1, INCOMING=2, OUTGOING=3, BLOCKED=4;
    static final int TYPE_IN=1, TYPE_OUT=2, TYPE_MISSED=3, TYPE_REJECTED=5, TYPE_BLOCKED=6;
    static final class Entry {
        final String number,name,account; final long date,duration; final int type; final boolean favorite,publicNumber;
        Entry(String number,String name,String account,long date,long duration,int type,boolean favorite,boolean publicNumber){
            this.number=number==null?"":number;this.name=name==null?"":name;this.account=account==null?"":account;
            this.date=date;this.duration=Math.max(0,duration);this.type=type;this.favorite=favorite;this.publicNumber=publicNumber;
        }
        String key(){return ShieldRules.normalize(number);}
        boolean dialable(){return !key().isEmpty();}
    }
    static final class Group {
        final LocalDate day; final List<Entry> calls=new ArrayList<>();
        Group(LocalDate day,Entry first){this.day=day;calls.add(first);}
        Entry first(){return calls.get(0);}
        boolean accepts(Entry e,LocalDate d){Entry prev=calls.get(calls.size()-1);
            return day.equals(d)&&e.dialable()&&prev.key().equals(e.key())&&prev.type==e.type&&prev.account.equals(e.account);
        }
    }
    static boolean matches(Entry e,int filter){
        switch(filter){case MISSED:return e.type==TYPE_MISSED;case INCOMING:return e.type==TYPE_IN;case OUTGOING:return e.type==TYPE_OUT;case BLOCKED:return e.type==TYPE_BLOCKED||e.type==TYPE_REJECTED;default:return true;}
    }
    static boolean search(Entry e,String query){
        String q=query.trim().toLowerCase(Locale.ROOT);
        if(q.isEmpty())return true;
        if(e.name.toLowerCase(Locale.ROOT).contains(q)||e.number.toLowerCase(Locale.ROOT).contains(q))return true;
        String normalized=ShieldRules.normalize(q);
        return !normalized.isEmpty()&&e.key().contains(normalized);
    }
    /** Absolute calendar date of the stored timestamp, in the user's current time zone. */
    static String fullDate(Entry e,ZoneId zone,Locale locale){
        return Instant.ofEpochMilli(e.date).atZone(zone).toLocalDate()
            .format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.FULL).withLocale(locale));
    }
    /** Exact normalized number only. Never associate unrelated private/withheld calls. */
    static List<Entry> details(List<Entry> entries,Group selected,boolean all){
        List<Entry> result=new ArrayList<>();
        Entry first=selected.first();
        if(!all||!first.dialable())result.addAll(selected.calls);
        else{
            String key=first.key();
            for(Entry e:entries)if(e.dialable()&&key.equals(e.key()))result.add(e);
            if(result.isEmpty())result.addAll(selected.calls);
        }
        result.sort(Comparator.comparingLong((Entry e)->e.date).reversed());
        return result;
    }
    static List<Group> groups(List<Entry> entries,int filter,String query,ZoneId zone){
        List<Group> groups=new ArrayList<>();Group current=null;
        // A hidden call breaks adjacency: separate real-world call sequences remain separate.
        for(Entry e:entries){
            if(!matches(e,filter)||!search(e,query)){current=null;continue;}
            LocalDate day=Instant.ofEpochMilli(e.date).atZone(zone).toLocalDate();
            if(current!=null&&current.accepts(e,day))current.calls.add(e);
            else{current=new Group(day,e);groups.add(current);}
        }
        return groups;
    }
}
