package com.jbatomic.phone;
import java.util.List;
public final class PhoneReadinessTest {
    public static void main(String[] args){
        if(!PhoneReadiness.missing(true,true,true,true,true,true).isEmpty())throw new AssertionError("ready");
        if(!PhoneReadiness.missing(true,true,true,true,true,false).equals(List.of(PhoneReadiness.Check.FULL_SCREEN)))throw new AssertionError("full screen");
        if(!PhoneReadiness.missing(true,true,true,false,false,true).equals(List.of(PhoneReadiness.Check.NOTIFICATIONS,PhoneReadiness.Check.CHANNEL)))throw new AssertionError("notifications");
        if(PhoneReadiness.missing(false,false,false,false,false,false).size()!=6)throw new AssertionError("all");
        for(int i=0;i<64;i++){
            boolean[] b=new boolean[6];for(int j=0;j<6;j++)b[j]=(i&(1<<j))!=0;
            List<PhoneReadiness.Check> actual=PhoneReadiness.missing(b[0],b[1],b[2],b[3],b[4],b[5]);
            if(actual.size()!=6-Integer.bitCount(i))throw new AssertionError("mask "+i);
            for(int j=0;j<6;j++)if(actual.contains(PhoneReadiness.Check.values()[j])==b[j])throw new AssertionError("check "+j);
        }
        System.out.println("PhoneReadiness: 68 scenarios passed");
    }
}
