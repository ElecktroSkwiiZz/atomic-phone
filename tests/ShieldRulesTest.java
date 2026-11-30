import com.jbatomic.phone.ShieldRules;
import java.util.Set;
public class ShieldRulesTest {
  static void check(boolean ok){if(!ok)throw new AssertionError("Shield rule failed");}
  public static void main(String[] args){
    check(ShieldRules.normalize("+33 6 12 34 56 78").equals("0612345678"));
    check(ShieldRules.normalize("0033612345678").equals("0612345678"));
    check(ShieldRules.blocked("+33612345678",Set.of("0612345678"),false));
    check(!ShieldRules.blocked("0162123456",Set.of(),false));
    check(ShieldRules.blocked("0162123456",Set.of(),true));
    check(!ShieldRules.blocked("01621234567",Set.of(),true));
    check(!ShieldRules.blocked(null,Set.of(),true));
    check(!ShieldRules.blocked("112",Set.of("112"),true));
    check(!ShieldRules.blocked("0612345678",Set.of(),true));
    System.out.println("9 shield checks passed");
  }
}