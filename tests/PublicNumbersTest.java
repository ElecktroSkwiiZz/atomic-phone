package com.jbatomic.phone;
public class PublicNumbersTest {
    static void check(boolean ok){if(!ok)throw new AssertionError("Public number lookup failed");}
    public static void main(String[] args){
        check("Assurance Maladie (CPAM)".equals(PublicNumbers.lookup("3646")));
        check("Assurance Maladie (CPAM)".equals(PublicNumbers.lookup("+33 3646")));
        check("Assurance Maladie (CPAM)".equals(PublicNumbers.lookup("0033 1 84 90 36 46")));
        check("CAF".equals(PublicNumbers.lookup("32 30")));
        check("France Travail".equals(PublicNumbers.lookup("09 72 72 39 49")));
        check("Assurance retraite".equals(PublicNumbers.lookup("+33 9 71 10 39 60")));
        check("Secours — numéro de rappel".equals(PublicNumbers.lookup("0800 112 112")));
        check(PublicNumbers.lookup("0612343646")==null);
        check(PublicNumbers.lookup("3646#")==null);
        check(PublicNumbers.lookup(null)==null);
        System.out.println("10 public directory checks passed");
    }
}
