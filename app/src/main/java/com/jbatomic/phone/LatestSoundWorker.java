package com.jbatomic.phone;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A single active job and a single replaceable pending job. Callers cancel active jobs cooperatively. */
final class LatestSoundWorker {
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private Runnable pending;
    private boolean running,closed;
    synchronized void replace(Runnable job){
        if(closed)return;
        pending=job;
        if(!running){running=true;executor.execute(this::drain);}
    }
    synchronized void clear(){pending=null;}
    synchronized boolean busy(){return running||pending!=null;}
    private void drain(){
        while(true){
            Runnable job;
            synchronized(this){
                job=pending;pending=null;
                if(closed||job==null){running=false;return;}
            }
            try{job.run();}catch(RuntimeException ignored){}
        }
    }
    synchronized void close(){closed=true;pending=null;executor.shutdownNow();}
}
