package transformfixture;

public class ProtectedChild extends transformfixture.base.ProtectedBase {
    public static int read(ProtectedChild other) { return other.value; }
    public static int call(ProtectedChild other, int amount) { return other.compute(amount); }
}
