package transformfixture;

public class Target {
    public static int bodies;
    private volatile int secret = 7;
    private static long shared = 9;
    private final int locked = 1;

    public static int integer(int value) {
        bodies++;
        if (value < 0) { throw new IllegalArgumentException("negative"); }
        return value * 2;
    }
    public long wide(long first, double middle, long last) { bodies++; return first + (long) middle + last; }
    public String text(String value) { bodies++; return value.trim(); }
    public static void action(boolean enabled) { if (enabled) { bodies++; } }
    public static double floating(double value) { return value / 2; }
    public static int[] array(int[] value) { return value; }
    private String hidden(int value) { return "secret" + value; }
    private static void explode() { throw new IllegalStateException("invoked failure"); }
}
