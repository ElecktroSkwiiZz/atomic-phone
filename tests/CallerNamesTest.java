package com.jbatomic.phone;
public final class CallerNamesTest {
    static void eq(String expected,String actual){if(!expected.equals(actual))throw new AssertionError(expected+" != "+actual);}
    public static void main(String[] args){
        eq("Contact",CallerNames.choose(true,"+33612345678","Contact","Public","Network","Unknown"));
        eq("Public",CallerNames.choose(true,"3646",null,"Public","Network","Unknown"));
        eq("Network",CallerNames.choose(true,"0612345678","","","Network","Unknown"));
        eq("0612345678",CallerNames.choose(true,"0612345678",null,null,"+33612345678","Unknown"));
        eq("Unknown",CallerNames.choose(false,"0612345678","Contact","Public","Network","Unknown"));
        eq("Unknown",CallerNames.choose(true,"",null,null,null,"Unknown"));
        eq("Contact",CallerNames.choose(true,"0612345678"," Contact ",null,null,"Unknown"));
        System.out.println("CallerNames tests passed");
    }
}
