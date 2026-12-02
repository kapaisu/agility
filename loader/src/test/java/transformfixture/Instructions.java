package transformfixture;

public class Instructions {
    public static long shared = 4;
    public double amount = 2.5;
    public static int effects;
    public static int interfaceCall(java.util.List<?> values) { return values.size(); }
    public static int calls(int value) { int first = Math.max(value, 3); return Math.max(first, 7); }
    public static int exits(int value) { if (value < 0) { return -1; } return value + 5; }
    public static String constants(int value) { long a = 12345678900L; double b = 4.25; return "literal" + (value + 5) + a + b; }
    public long fields(long value) { shared = value; amount = value + 0.5; return shared + (long) amount; }
    public static int localValues(int value, String text) {
        int doubled = value * 2;
        long wide = value + 10L;
        double floating = value + 0.25;
        String clean = text.trim();
        return consume(doubled, wide, floating, clean);
    }
    public static int localWriteback(int value, String text) {
        int doubled = value * 2;
        String clean = text.trim();
        noop();
        return doubled + clean.length();
    }
    public static void noop() {}
    public static int consume(int value, long wide, double floating, String text) {
        return value + (int) wide + (int) floating + text.length();
    }
    public static String instance(String text, int amount) { return text.substring(amount); }
    public static long wide(long a, double b) { return Math.round(a + b); }
    public static void effect(int amount) { effects += amount; }
    public static int voidCall(int amount) { effect(amount); return effects; }
    public static int fails(int denominator) { return Math.floorDiv(8, denominator); }
    public static Object initialized(boolean flag) { Object value; if (flag) { value = "yes"; } else { value = Integer.valueOf(3); } return value; }
    public static String allocated() { String text = new String(new char[]{'a'}); return text; }
}
