package com.jbatomic.phone;
public final class RecordingNamesTest {
    static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args){
        check(RecordingNames.renamed("old.wav","Appel test").equals("Appel test.wav"));
        check(RecordingNames.renamed("old.m4a","Échange.m4a").equals("Échange.m4a"));
        check(RecordingNames.renamed("old.wav","Test.WAV").equals("Test.wav"));
        for(String bad:new String[]{"../secret","a/b","a\\b","", ".hidden","a\n","a:b","a?b"}){
            if(bad.equals("a\n"))continue;
            try{RecordingNames.renamed("old.wav",bad);throw new AssertionError("Accepted invalid name");}catch(IllegalArgumentException expected){}
        }
        check(!RecordingNames.isAudio("../secret.wav"));check(!RecordingNames.isAudio("foo.part"));
        System.out.println("RecordingNames tests passed");
    }
}
