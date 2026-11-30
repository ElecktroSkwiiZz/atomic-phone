package com.jbatomic.phone;
/** Android Telecom route bit values, kept independent of Android for unit tests. */
final class AudioCycle {
    static final int EAR=1, BLUETOOTH=2, WIRED=4, SPEAKER=8;
    private static final int[] ORDER={EAR,SPEAKER,BLUETOOTH,WIRED};
    static int next(int current,int mask){
        int index=-1;
        for(int i=0;i<ORDER.length;i++)if(ORDER[i]==current)index=i;
        for(int step=1;step<=ORDER.length;step++){
            int candidate=ORDER[(index+step)%ORDER.length];
            if((mask&candidate)!=0)return candidate;
        }
        return 0;
    }
}
