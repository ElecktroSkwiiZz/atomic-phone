package com.jbatomic.phone;
import java.io.*;
import java.nio.file.Files;
public final class CaptureWavTest{
    static int le(byte[] b,int at){return (b[at]&255)|((b[at+1]&255)<<8)|((b[at+2]&255)<<16)|((b[at+3]&255)<<24);}
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    public static void main(String[] args)throws Exception{
        for(int rate:new int[]{8000,16000,48000}){
            File f=File.createTempFile("atomic-test",".wav");
            try{
                byte[] pcm=new byte[rate*2];pcm[0]=42;
                try(CaptureWav w=new CaptureWav(f,rate)){w.append(pcm);check(w.useful(),"signal");}
                byte[] b=Files.readAllBytes(f.toPath());check(b.length==44+pcm.length,"file length");check(le(b,4)==36+pcm.length,"RIFF size");check(le(b,24)==rate,"rate");check(le(b,40)==pcm.length,"data size");check(b[44]==42,"samples");
                try(CaptureWav w=new CaptureWav(f,rate)){w.append(new byte[rate*2]);check(!w.useful(),"silence");}
                try(CaptureWav w=new CaptureWav(f,rate)){try{w.append(new byte[3]);throw new AssertionError("unaligned accepted");}catch(IOException expected){}}
            }finally{f.delete();}
        }
        System.out.println("CaptureWav tests passed");
    }
}
