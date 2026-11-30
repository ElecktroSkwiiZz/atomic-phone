package com.jbatomic.phone;
import java.io.*;

/** PCM16 mono WAV writer with a bounded data length and final header. */
final class CaptureWav implements Closeable {
    private final RandomAccessFile file;
    private final int rate;
    private long bytes;
    private boolean signal;
    CaptureWav(File path,int rate)throws IOException{
        if(rate!=8000&&rate!=16000&&rate!=48000)throw new IllegalArgumentException("Invalid rate");
        this.rate=rate;file=new RandomAccessFile(path,"rw");
        try{file.setLength(0);header();}catch(IOException e){file.close();throw e;}
    }
    private void le(int value,int n)throws IOException{for(int i=0;i<n;i++)file.write((value>>>(8*i))&255);}
    private void header()throws IOException{
        file.seek(0);file.writeBytes("RIFF");le((int)(36+bytes),4);file.writeBytes("WAVEfmt ");le(16,4);le(1,2);le(1,2);le(rate,4);le(rate*2,4);le(2,2);le(16,2);file.writeBytes("data");le((int)bytes,4);
    }
    void append(byte[] pcm)throws IOException{
        if(pcm==null||(pcm.length&1)!=0||bytes+pcm.length>512L*1024*1024)throw new IOException("Invalid PCM or recording limit");
        file.write(pcm);bytes+=pcm.length;
        if(!signal)for(byte b:pcm)if(b!=0){signal=true;break;}
    }
    boolean useful(){return bytes>=rate*2/4&&signal;}
    @Override public void close()throws IOException{try{header();file.getFD().sync();}finally{file.close();}}
}
