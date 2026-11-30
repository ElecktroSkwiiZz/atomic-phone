package com.jbatomic.phone;
public class AudioCycleTest {
    static void check(boolean ok){if(!ok)throw new AssertionError("Audio cycle failed");}
    public static void main(String[] args){
        int e=AudioCycle.EAR,s=AudioCycle.SPEAKER,b=AudioCycle.BLUETOOTH,w=AudioCycle.WIRED;
        check(AudioCycle.next(e,e|s)==s);
        check(AudioCycle.next(s,e|s)==e);
        check(AudioCycle.next(s,e|s|b)==b);
        check(AudioCycle.next(b,e|s|b)==e);
        check(AudioCycle.next(s,s|w)==w);
        check(AudioCycle.next(w,s|w)==s);
        check(AudioCycle.next(b,e|s)==e);
        check(AudioCycle.next(0,s|b)==s);
        check(AudioCycle.next(e,e)==e);
        check(AudioCycle.next(e,0)==0);
        check(AudioCycle.next(b,e|s|b|w)==w);
        check(AudioCycle.next(w,e|s|b|w)==e);
        System.out.println("12 audio cycle checks passed");
    }
}
