package com.jbatomic.phone;

import java.io.ByteArrayOutputStream;

/** Streaming conversion of interleaved little-endian PCM16 to 8, 16 or 48 kHz mono.
 * Retains fractional sample phase across decoder chunks. Averaging reduces downsampling aliasing. */
final class PcmTelephone {
    private final int inputRate,channels,outputRate;
    private int phase=0, count=0;
    private long sum=0;
    PcmTelephone(int rate,int channels){this(rate,channels,16000);}
    PcmTelephone(int rate,int channels,int outputRate){
        if(outputRate!=8000&&outputRate!=16000&&outputRate!=48000)throw new IllegalArgumentException("Invalid output PCM");
        if(rate<8000||rate>48000||(channels!=1&&channels!=2))throw new IllegalArgumentException("Invalid input PCM");
        inputRate=rate;this.channels=channels;this.outputRate=outputRate;
    }
    byte[] convert(byte[] input){
        int frame=channels*2;
        if(input.length%frame!=0)throw new IllegalArgumentException("Unaligned PCM");
        ByteArrayOutputStream out=new ByteArrayOutputStream(input.length);
        for(int i=0;i<input.length;i+=frame){
            int sample=sample(input,i);
            if(channels==2)sample=(sample+sample(input,i+2))/2;
            sum+=sample;count++;phase+=outputRate;
            while(phase>=inputRate){
                int value=count==0?sample:(int)(sum/count);
                out.write(value&255);out.write((value>>8)&255);
                phase-=inputRate;sum=0;count=0;
            }
        }
        return out.toByteArray();
    }
    private static short sample(byte[] b,int i){return (short)((b[i]&255)|(b[i+1]<<8));}
}
