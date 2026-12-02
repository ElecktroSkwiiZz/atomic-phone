package com.jbatomic.phone;
import java.util.ArrayList;
import java.util.List;

/** Only calling essentials affect readiness; optional features cannot block normal calls. */
final class PhoneReadiness {
    enum Check { DIALER, CALL, SIM, NOTIFICATIONS, CHANNEL, FULL_SCREEN }
    static List<Check> missing(boolean dialer,boolean call,boolean sim,boolean notifications,boolean channel,boolean fullScreen){
        ArrayList<Check> result=new ArrayList<>();
        if(!dialer)result.add(Check.DIALER);
        if(!call)result.add(Check.CALL);
        if(!sim)result.add(Check.SIM);
        if(!notifications)result.add(Check.NOTIFICATIONS);
        if(!channel)result.add(Check.CHANNEL);
        if(!fullScreen)result.add(Check.FULL_SCREEN);
        return result;
    }
}
