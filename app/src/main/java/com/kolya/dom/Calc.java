package com.kolya.dom;

/** Простой калькулятор для строки поиска: + - * / и скобки. */
final class Calc {
    private final String s;
    private int i;

    private Calc(String s) { this.s = s; }

    static String eval(String q) {
        String s = q.replace(" ", "").replace(',', '.').replace('×', '*').replace('÷', '/');
        if (!s.matches("[0-9.+\\-*/()]+") || !s.matches(".*[0-9)][+\\-*/].*")) return null;
        try {
            Calc c = new Calc(s);
            double v = c.sum();
            if (c.i != s.length() || Double.isNaN(v) || Double.isInfinite(v)) return null;
            return v == Math.rint(v) && Math.abs(v) < 1e15 ? String.valueOf((long) v) : String.valueOf(Math.round(v * 1e6) / 1e6);
        } catch (Exception e) { return null; }
    }

    private double sum() {
        double v = product();
        while (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-'))
            v = s.charAt(i++) == '+' ? v + product() : v - product();
        return v;
    }

    private double product() {
        double v = atom();
        while (i < s.length() && (s.charAt(i) == '*' || s.charAt(i) == '/'))
            v = s.charAt(i++) == '*' ? v * atom() : v / atom();
        return v;
    }

    private double atom() {
        if (s.charAt(i) == '-') { i++; return -atom(); }
        if (s.charAt(i) == '(') { i++; double v = sum(); i++; return v; }
        int start = i;
        while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
        return Double.parseDouble(s.substring(start, i));
    }
}
