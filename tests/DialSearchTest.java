package com.jbatomic.phone;
public class DialSearchTest {
    static void check(boolean ok){if(!ok)throw new AssertionError("T9 rule failed");}
    public static void main(String[] args){
        check(DialSearch.t9("Élodie").equals("356343"));
        check(DialSearch.t9("Jean Baptiste").equals("532622784783"));
        check(DialSearch.digits("+33 6 12 34 56 78").equals("33612345678"));
        check(DialSearch.matches("356","0612345678",DialSearch.t9("Élodie")));
        check(DialSearch.matches("1234","0612345678",""));
        check(!DialSearch.matches("3","0612345678","356343"));
        check(!DialSearch.matches("999","0612345678","356343"));
        System.out.println("7 T9 checks passed");
    }
}