package com.jbatomic.phone;

import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class LatestSoundWorkerTest {
    private static void waitFor(CountDownLatch l){
        try{if(!l.await(5,TimeUnit.SECONDS))throw new AssertionError("timeout");}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new AssertionError(e);}
    }
    public static void main(String[] args){
        LatestSoundWorker worker=new LatestSoundWorker();
        CopyOnWriteArrayList<Integer> events=new CopyOnWriteArrayList<>();
        CountDownLatch started=new CountDownLatch(1),release=new CountDownLatch(1),done=new CountDownLatch(1);
        try{
            worker.replace(()->{events.add(1);started.countDown();waitFor(release);events.add(2);});
            waitFor(started);
            for(int i=0;i<100;i++)worker.replace(()->events.add(-1));
            worker.replace(()->{events.add(3);done.countDown();});
            release.countDown();waitFor(done);
            if(!events.equals(List.of(1,2,3)))throw new AssertionError(events.toString());
            CountDownLatch active=new CountDownLatch(1),unblock=new CountDownLatch(1),finalJob=new CountDownLatch(1);
            AtomicInteger stale=new AtomicInteger();
            worker.replace(()->{active.countDown();waitFor(unblock);});waitFor(active);
            worker.replace(stale::incrementAndGet);worker.clear();
            worker.replace(finalJob::countDown);unblock.countDown();waitFor(finalJob);
            if(stale.get()!=0)throw new AssertionError("cleared work ran");
            System.out.println("LatestSoundWorker: rapid replacement and cancellation passed");
        }finally{release.countDown();worker.close();}
    }
}
