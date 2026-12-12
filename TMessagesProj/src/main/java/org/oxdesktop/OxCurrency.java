/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import org.json.JSONObject;
import org.telegram.messenger.ApplicationLoader;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Currencies for inline math (desktop EvaluateCurrency), with the desktop's bundled currencies.json rates. */
final class OxCurrency {

    private static final class Entry {
        String code;
        String tag;
        double perUsd;
        int exp;
    }

    private static final String[][] EXTRA = {
        {"$", "USD"},
        {"\u20ac", "EUR"},
        {"\u20bd", "RUB"},
        {"\u00a3", "GBP"},
        {"\u20b4", "UAH"},
        {"\u20b8", "KZT"},
        {"\u20ba", "TRY"},
        {"\u20b9", "INR"},
        {"\u20a9", "KRW"},
        {"\u20ab", "VND"},
        {"\u20aa", "ILS"},
        {"\u0e3f", "THB"},
        {"\u20b1", "PHP"},
        {"\u00a5", "JPY"},
        {"\uffe5", "JPY"},
        {"z\u0142", "PLN"},
        {"\u0434\u043e\u043b\u043b\u0430\u0440", "USD"},
        {"\u0434\u043e\u043b\u043b\u0430\u0440\u0430", "USD"},
        {"\u0434\u043e\u043b\u043b\u0430\u0440\u043e\u0432", "USD"},
        {"\u0434\u043e\u043b\u043b\u0430\u0440\u044b", "USD"},
        {"dollar", "USD"},
        {"dollars", "USD"},
        {"\u0435\u0432\u0440\u043e", "EUR"},
        {"euro", "EUR"},
        {"euros", "EUR"},
        {"\u0440\u0443\u0431", "RUB"},
        {"\u0440\u0443\u0431\u043b\u044c", "RUB"},
        {"\u0440\u0443\u0431\u043b\u044f", "RUB"},
        {"\u0440\u0443\u0431\u043b\u0435\u0439", "RUB"},
        {"\u0440\u0443\u0431\u043b\u0438", "RUB"},
        {"\u0444\u0443\u043d\u0442", "GBP"},
        {"\u0444\u0443\u043d\u0442\u0430", "GBP"},
        {"\u0444\u0443\u043d\u0442\u043e\u0432", "GBP"},
        {"pound", "GBP"},
        {"pounds", "GBP"},
        {"\u0433\u0440\u0438\u0432\u043d\u0430", "UAH"},
        {"\u0433\u0440\u0438\u0432\u0435\u043d", "UAH"},
        {"\u0433\u0440\u0438\u0432\u043d\u044b", "UAH"},
        {"\u0442\u0435\u043d\u0433\u0435", "KZT"},
        {"\u043b\u0438\u0440", "TRY"},
        {"\u043b\u0438\u0440\u0430", "TRY"},
        {"\u043b\u0438\u0440\u044b", "TRY"},
        {"\u044e\u0430\u043d\u044c", "CNY"},
        {"\u044e\u0430\u043d\u0435\u0439", "CNY"},
        {"\u0438\u0435\u043d", "JPY"},
        {"\u0439\u0435\u043d", "JPY"},
        {"\u0444\u0440\u0430\u043d\u043a", "CHF"},
        {"\u0437\u043b\u043e\u0442\u044b\u0439", "PLN"},
        {"\u0437\u043b\u043e\u0442\u044b\u0445", "PLN"},
        {"\u043b\u0430\u0440\u0438", "GEL"},
        {"\u0434\u0438\u0440\u0445\u0430\u043c", "AED"},
        {"\u0434\u0438\u0440\u0445\u0430\u043c\u043e\u0432", "AED"},
        {"\u0441\u0443\u043c", "UZS"},
        {"\u0441\u043e\u043c", "KGS"},
        {"\u043c\u0430\u043d\u0430\u0442", "AZN"},
        {"ton", "GRAM"},
    };

    private static HashMap<String, Entry> byCode;
    private static HashMap<String, String> aliases;

    private static final Pattern STARS = Pattern.compile("^(\\d+)\\s*(?:stars|\\u0437\\u0432[\\u0435\\u0451]\\u0437\\u0434[a-z\\u0430-\\u044f]*)$");
    private static final Pattern SIMPLE = Pattern.compile("^([0-9.,]+)\\s*([$\\u20ac\\u20bd\\u00a3\\u20b4\\u20b8\\u20ba\\u20b9\\u20a9\\u20ab\\u20aa\\u0e3f\\u20b1\\u00a5\\uffe5]|[a-z]{3})$");
    private static final Pattern PAIR = Pattern.compile("^([0-9.,]+)\\s*([k\\u043a\\u043cm](?![a-z\\u0430-\\u044f]))?\\s*([^\\s0-9]+)\\s+(?:to|\\u0432)\\s+([^\\s0-9]+)$");

    private OxCurrency() {
    }

    private static void add(String code, String tag, double perUsd, int exp) {
        if (perUsd <= 0) {
            return;
        }
        final Entry e = new Entry();
        e.code = code.toUpperCase(Locale.ROOT);
        e.tag = tag;
        e.perUsd = perUsd;
        e.exp = exp;
        byCode.put(e.code, e);
        aliases.put(code.toLowerCase(Locale.ROOT), e.code);
    }

    private static synchronized void load() {
        if (byCode != null) {
            return;
        }
        byCode = new HashMap<>();
        aliases = new HashMap<>();
        try (InputStream in = ApplicationLoader.applicationContext.getAssets().open("ox/currencies.json")) {
            final ByteArrayOutputStream out = new ByteArrayOutputStream();
            final byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            final JSONObject obj = new JSONObject(out.toString("UTF-8"));
            for (Iterator<String> it = obj.keys(); it.hasNext(); ) {
                final String key = it.next();
                final JSONObject item = obj.optJSONObject(key);
                if (item == null) {
                    continue;
                }
                final String code = item.optString("code", key).toUpperCase(Locale.ROOT);
                final int exp = item.optInt("exp", 2);
                final double minAmount = item.optDouble("min_amount", 0);
                if (minAmount <= 0) {
                    continue;
                }
                add(code, code.equals("USD") ? "$" : code, minAmount / Math.pow(10, exp), exp);
                final String title = item.optString("title", "").toLowerCase(Locale.ROOT);
                if (!title.isEmpty() && !aliases.containsKey(title)) {
                    aliases.put(title, code);
                }
                final String symbol = item.optString("symbol", code);
                if (!symbol.isEmpty() && !symbol.equals("$") && !symbol.equals("kr") && !aliases.containsKey(symbol.toLowerCase(Locale.ROOT))) {
                    aliases.put(symbol.toLowerCase(Locale.ROOT), code);
                }
                final String nativeSym = item.optString("native", "");
                if (!nativeSym.isEmpty() && !nativeSym.equals("$") && !nativeSym.equals("kr") && !nativeSym.equals("\u00a3") && !aliases.containsKey(nativeSym.toLowerCase(Locale.ROOT))) {
                    aliases.put(nativeSym.toLowerCase(Locale.ROOT), code);
                }
            }
        } catch (Exception ignore) {
        }
        if (byCode.isEmpty()) {
            add("USD", "$", 1.0, 2);
            add("EUR", "EUR", 0.92, 2);
            add("RUB", "RUB", 89.22, 2);
            add("GBP", "GBP", 0.78, 2);
        }
        add("GRAM", "GRAM", 50.0, 2);
        for (String[] a : EXTRA) {
            if (byCode.containsKey(a[1])) {
                aliases.put(a[0], a[1]);
            }
        }
    }

    private static Entry find(String token) {
        final String key = token.trim().toLowerCase(Locale.ROOT);
        final String code = aliases.get(key);
        if (code != null && byCode.containsKey(code)) {
            return byCode.get(code);
        }
        return byCode.get(key.toUpperCase(Locale.ROOT));
    }

    private static String f(double v, int digits) {
        return String.format(Locale.ROOT, "%." + digits + "f", v);
    }

    private static String amount(double value, int exp) {
        if (value > 0 && value < 0.01) {
            return new java.math.BigDecimal(value).round(new java.math.MathContext(4)).stripTrailingZeros().toPlainString();
        }
        return f(value, exp <= 0 ? 0 : Math.min(exp, 3));
    }

    static String evaluate(String text) {
        final String lower = text.toLowerCase(Locale.ROOT).trim();
        Matcher m = STARS.matcher(lower);
        final boolean stars = m.matches();
        final Matcher simple = SIMPLE.matcher(lower);
        final Matcher pair = PAIR.matcher(lower);
        if (!stars && !simple.matches() && !pair.matches()) {
            return null;
        }
        load();
        final double rubPerUsd = byCode.containsKey("RUB") ? byCode.get("RUB").perUsd : 89.22;
        final double eurPerUsd = byCode.containsKey("EUR") ? byCode.get("EUR").perUsd : 0.92;
        try {
            if (stars) {
                final double usd = Long.parseLong(m.group(1)) * 0.02;
                return "$" + f(usd, 2) + " (~" + Math.round(usd * rubPerUsd) + " \u20bd)";
            }
            if (simple.matches()) {
                final double val = Double.parseDouble(simple.group(1).replace(',', '.'));
                final Entry src = find(simple.group(2));
                if (src != null) {
                    final double usd = val / src.perUsd;
                    if (src.code.equals("USD")) {
                        return "~" + f(usd * eurPerUsd, 2) + " \u20ac (~" + Math.round(usd * rubPerUsd) + " \u20bd)";
                    } else if (src.code.equals("RUB")) {
                        return "$" + f(usd, 2) + " (~" + f(usd * eurPerUsd, 2) + " \u20ac)";
                    }
                    return "$" + f(usd, 2) + " (~" + Math.round(usd * rubPerUsd) + " \u20bd)";
                }
            }
            if (pair.matches()) {
                double val = Double.parseDouble(pair.group(1).replace(',', '.'));
                final String mult = pair.group(2);
                if ("k".equals(mult) || "\u043a".equals(mult)) {
                    val *= 1000;
                } else if ("m".equals(mult) || "\u043c".equals(mult)) {
                    val *= 1000000;
                }
                final Entry from = find(pair.group(3));
                final Entry to = find(pair.group(4));
                if (from != null && to != null) {
                    return amount(val / from.perUsd * to.perUsd, to.exp) + " " + to.tag;
                }
            }
        } catch (NumberFormatException ignore) {
        }
        return null;
    }
}
