import com.phoneuse.organism.*;
import java.util.*;
public class CoreSmoke {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static Homeostasis.Vitals v(int b,int t,boolean low) { return new Homeostasis.Vitals(b,t,false,low,false,true,true); }
    public static void main(String[] args) {
        Homeostasis h=new Homeostasis();
        check(h.update(v(90,0,false)).mode==Homeostasis.Mode.NORMAL);
        check(h.update(v(15,0,false)).mode==Homeostasis.Mode.CONSERVE);
        check(h.update(v(90,3,false)).mode==Homeostasis.Mode.DEGRADED);
        check(h.update(v(90,0,false)).mode==Homeostasis.Mode.RECOVERY);
        check(h.update(v(90,0,false)).mode==Homeostasis.Mode.RECOVERY);
        check(h.update(v(90,0,false)).mode==Homeostasis.Mode.NORMAL);
        check(h.update(v(90,0,true)).deferOptionalWork);
        check(ReasoningPolicy.strictMajority(Arrays.asList("x","y","x")).get().equals("x"));
        check(!ReasoningPolicy.strictMajority(Arrays.asList("x","y",null)).isPresent());
        check(ReasoningPolicy.candidates(ReasoningPolicy.Kind.DEVICE_ACTION,Homeostasis.Mode.NORMAL,5)==1);
        check(ReasoningPolicy.candidates(ReasoningPolicy.Kind.VERIFIABLE_REASONING,Homeostasis.Mode.NORMAL,5)==5);
        check(ReasoningPolicy.candidates(ReasoningPolicy.Kind.VERIFIABLE_REASONING,Homeostasis.Mode.DEGRADED,5)==1);
        System.out.println("PASS: 12 core assertions");
    }
}
