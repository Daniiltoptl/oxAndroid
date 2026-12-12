/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import android.text.Editable;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Inline math in the message field (desktop inline_math): typing "expression=" and a space puts the
 * result after "=". Supports + - * / ^ %, parentheses, × ÷, hex(N), dec(N, radix) and "N% of M".
 * Time zones, currencies and units of the desktop are not ported.
 */
public final class OxMath {

    private static final Pattern HEX = Pattern.compile("^hex\\(\\s*(\\d+)\\s*\\)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern DEC = Pattern.compile("^dec\\(\\s*([0-9a-fA-F]+)\\s*,\\s*(\\d+)\\s*\\)$");
    private static final Pattern PCT_OF = Pattern.compile("^([0-9.,]+)\\s*%\\s*(?:of|от)\\s*([0-9.,]+)$", Pattern.CASE_INSENSITIVE);

    private static boolean applying;

    private OxMath() {
    }

    /** Called after each change of the message field. */
    public static void onTextChanged(Editable editable) {
        if (applying || editable == null || !OxConfig.getBool("inline_math")) {
            return;
        }
        final String text = editable.toString();
        if (!text.endsWith("= ")) {
            return;
        }
        final String withEquals = text.substring(0, text.length() - 1);
        final String value = value(withEquals);
        if (value == null) {
            return;
        }
        applying = true;
        try {
            editable.insert(withEquals.length(), value);
        } finally {
            applying = false;
        }
    }

    /** The result for text ending with "=", or null. */
    static String value(String text) {
        if (!text.endsWith("=")) {
            return null;
        }
        final String body = text.substring(0, text.length() - 1);
        int start = body.length();
        while (start > 0) {
            final char ch = body.charAt(start - 1);
            if (ch == '\n' || ch == '\r') {
                break;
            }
            start--;
        }
        final String query = body.substring(start).trim();
        if (query.isEmpty()) {
            return null;
        }
        Matcher m = HEX.matcher(query);
        if (m.matches()) {
            try {
                return "0x" + Long.toHexString(Long.parseLong(m.group(1)));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        m = DEC.matcher(query);
        if (m.matches()) {
            try {
                return String.valueOf(Long.parseLong(m.group(1), Integer.parseInt(m.group(2))));
            } catch (Exception e) {
                return null;
            }
        }
        m = PCT_OF.matcher(query);
        if (m.matches()) {
            try {
                final double pct = Double.parseDouble(m.group(1).replace(',', '.'));
                final double base = Double.parseDouble(m.group(2).replace(',', '.'));
                return format(pct / 100.0 * base);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        final String expr = query.replace('×', '*').replace('÷', '/').replace(',', '.');
        boolean hasOperator = false;
        for (int i = 1; i < expr.length(); i++) {
            if ("+-*/^%".indexOf(expr.charAt(i)) >= 0) {
                hasOperator = true;
                break;
            }
        }
        if (!hasOperator) {
            return null;
        }
        try {
            final Parser parser = new Parser(expr);
            final double result = parser.parse();
            if (Double.isNaN(result) || Double.isInfinite(result)) {
                return null;
            }
            return format(result);
        } catch (Exception e) {
            return null;
        }
    }

    private static String format(double value) {
        if (Math.abs(value) < 1e9) {
            value = Math.round(value * 1e9) / 1e9;
        }
        if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            return String.valueOf((long) value);
        }
        return new BigDecimal(value).round(new java.math.MathContext(15)).stripTrailingZeros().toPlainString().toLowerCase(Locale.ROOT);
    }

    private static final class Parser {
        private final String s;
        private int pos;

        Parser(String s) {
            this.s = s;
        }

        double parse() {
            final double v = expression();
            skip();
            if (pos != s.length()) {
                throw new IllegalArgumentException();
            }
            return v;
        }

        private void skip() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
                pos++;
            }
        }

        private boolean eat(char c) {
            skip();
            if (pos < s.length() && s.charAt(pos) == c) {
                pos++;
                return true;
            }
            return false;
        }

        private double expression() {
            double v = term();
            while (true) {
                if (eat('+')) {
                    v += term();
                } else if (eat('-')) {
                    v -= term();
                } else {
                    return v;
                }
            }
        }

        private double term() {
            double v = power();
            while (true) {
                if (eat('*')) {
                    v *= power();
                } else if (eat('/')) {
                    v /= power();
                } else {
                    return v;
                }
            }
        }

        private double power() {
            final double base = unary();
            if (eat('^')) {
                return Math.pow(base, power());
            }
            return base;
        }

        private double unary() {
            if (eat('-')) {
                return -unary();
            }
            if (eat('+')) {
                return unary();
            }
            double v = primary();
            if (eat('%')) {
                v /= 100.0;
            }
            return v;
        }

        private double primary() {
            if (eat('(')) {
                final double v = expression();
                if (!eat(')')) {
                    throw new IllegalArgumentException();
                }
                return v;
            }
            skip();
            final int start = pos;
            while (pos < s.length() && (Character.isDigit(s.charAt(pos)) || s.charAt(pos) == '.')) {
                pos++;
            }
            if (start == pos) {
                throw new IllegalArgumentException();
            }
            return Double.parseDouble(s.substring(start, pos));
        }
    }
}
