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
        check(DialSearch.identity("+33 4 95 20 59 01").equals(DialSearch.identity("0495205901")));
        check(DialSearch.identity("0033495205901").equals("0495205901"));
        check(DialSearch.identity("+1 202 555 0143").equals("12025550143"));
        check(DialSearch.matchesEither("049520","33495205901","0495205901",""));
        check(DialSearch.matchesEither("3349520","0495205901","0495205901",""));
        check(DialSearch.matchesEither("003349520","0495205901","0495205901",""));
        System.out.println("13 T9 checks passed");
    }
}