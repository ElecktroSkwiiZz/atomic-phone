package com.jbatomic.phone;
import java.util.Arrays;
import java.io.ByteArrayOutputStream;
public final class PcmTelephoneTest {
    public static void main(String[] args){
        for(int rate:new int[]{8000,16000,22050,44100,48000})for(int channels:new int[]{1,2}){
            byte[] data=new byte[rate*channels*2];
            for(int i=0;i<data.length;i+=2){data[i]=(byte)0xe8;data[i+1]=3;}
            byte[] whole=new PcmTelephone(rate,channels).convert(data);
            if(whole.length!=32000)throw new AssertionError("sample count "+rate);
            for(int i=0;i<whole.length;i+=2)if(whole[i]!=(byte)0xe8||whole[i+1]!=3)throw new AssertionError("amplitude");
            PcmTelephone split=new PcmTelephone(rate,channels);ByteArrayOutputStream out=new ByteArrayOutputStream();
            int step=137*channels*2;
            for(int i=0;i<data.length;i+=step){byte[] b=split.convert(Arrays.copyOfRange(data,i,Math.min(i+step,data.length)));out.write(b,0,b.length);}
            if(!Arrays.equals(whole,out.toByteArray()))throw new AssertionError("chunk continuity");
        }
        System.out.println("PcmTelephone tests passed");
    }
}
