package com.jbatomic.phone;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
public final class SoundWaveTest {
    public static void main(String[] args){
        for(int i=0;i<4;i++){
            byte[] data=SoundWave.effect(i);
            ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            if(b.getInt(0)!=0x46464952||b.getInt(8)!=0x45564157||b.getInt(4)!=data.length-8||b.getInt(40)!=data.length-44||b.getInt(24)!=22050||b.getShort(34)!=16)throw new AssertionError("Invalid WAV "+i);
            int peak=0;for(int j=44;j<data.length;j+=2)peak=Math.max(peak,Math.abs((int)b.getShort(j)));
            if(peak<10000||peak>23000)throw new AssertionError("Invalid signal amplitude "+i);
        }
        System.out.println("SoundWave tests passed");
    }
}
