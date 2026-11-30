package com.jbatomic.phone;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Small standard mono PCM WAV effects, independent of Android's tone generator. */
final class SoundWave {
    private static final int RATE=22050;
    static byte[] effect(int index){
        int[][] frequencies={{880},{740,0,740},{523,784},{440,660,880}};
        int[][] durations={{280},{140,90,140},{130,230},{100,100,180}};
        if(index<0||index>=frequencies.length)throw new IllegalArgumentException("Invalid effect");
        int samples=0;for(int ms:durations[index])samples+=RATE*ms/1000;
        ByteBuffer b=ByteBuffer.allocate(44+samples*2).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt(36+samples*2).putInt(0x45564157);
        b.putInt(0x20746d66).putInt(16).putShort((short)1).putShort((short)1).putInt(RATE).putInt(RATE*2).putShort((short)2).putShort((short)16);
        b.putInt(0x61746164).putInt(samples*2);
        for(int i=0;i<durations[index].length;i++){
            int n=RATE*durations[index][i]/1000,f=frequencies[index][i];
            for(int j=0;j<n;j++){
                double fade=Math.min(1.0,Math.min(j,n-1-j)/(RATE*.008));
                b.putShort((short)(f==0?0:Math.round(23000*fade*Math.sin(2*Math.PI*f*j/RATE))));
            }
        }
        return b.array();
    }
}
