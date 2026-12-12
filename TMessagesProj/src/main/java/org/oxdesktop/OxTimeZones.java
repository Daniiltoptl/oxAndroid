/*
 * This is the source code of oxDesktop for Android, based on Telegram for Android.
 * It is licensed under GNU GPL v. 2 or later.
 */

package org.oxdesktop;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Time zones for inline math (desktop EvaluateTimeZone): "now in X", "15:00 X to Y", "15:00 in X", "3pm X". */
final class OxTimeZones {

    private static final HashMap<String, String> CITIES = new HashMap<>();
    private static final HashMap<String, Integer> ABBR = new HashMap<>();

    static {
        CITIES.put("new york", "America/New_York");
        CITIES.put("nyc", "America/New_York");
        CITIES.put("\u043d\u044c\u044e-\u0439\u043e\u0440\u043a", "America/New_York");
        CITIES.put("\u043d\u044c\u044e \u0439\u043e\u0440\u043a", "America/New_York");
        CITIES.put("miami", "America/New_York");
        CITIES.put("\u043c\u0430\u0439\u0430\u043c\u0438", "America/New_York");
        CITIES.put("boston", "America/New_York");
        CITIES.put("washington", "America/New_York");
        CITIES.put("\u0432\u0430\u0448\u0438\u043d\u0433\u0442\u043e\u043d", "America/New_York");
        CITIES.put("la", "America/Los_Angeles");
        CITIES.put("sf", "America/Los_Angeles");
        CITIES.put("san francisco", "America/Los_Angeles");
        CITIES.put("\u0441\u0430\u043d-\u0444\u0440\u0430\u043d\u0446\u0438\u0441\u043a\u043e", "America/Los_Angeles");
        CITIES.put("\u043b\u043e\u0441-\u0430\u043d\u0434\u0436\u0435\u043b\u0435\u0441", "America/Los_Angeles");
        CITIES.put("\u0447\u0438\u043a\u0430\u0433\u043e", "America/Chicago");
        CITIES.put("\u0442\u043e\u0440\u043e\u043d\u0442\u043e", "America/Toronto");
        CITIES.put("\u0440\u0438\u043e", "America/Sao_Paulo");
        CITIES.put("london", "Europe/London");
        CITIES.put("uk", "Europe/London");
        CITIES.put("\u043b\u043e\u043d\u0434\u043e\u043d", "Europe/London");
        CITIES.put("moscow", "Europe/Moscow");
        CITIES.put("msk", "Europe/Moscow");
        CITIES.put("\u043c\u043e\u0441\u043a\u0432\u0430", "Europe/Moscow");
        CITIES.put("\u043c\u0441\u043a", "Europe/Moscow");
        CITIES.put("\u043f\u0438\u0442\u0435\u0440", "Europe/Moscow");
        CITIES.put("\u0441\u0430\u043d\u043a\u0442-\u043f\u0435\u0442\u0435\u0440\u0431\u0443\u0440\u0433", "Europe/Moscow");
        CITIES.put("\u0441\u043f\u0431", "Europe/Moscow");
        CITIES.put("\u043a\u0430\u0437\u0430\u043d\u044c", "Europe/Moscow");
        CITIES.put("\u043a\u0430\u043b\u0438\u043d\u0438\u043d\u0433\u0440\u0430\u0434", "Europe/Kaliningrad");
        CITIES.put("\u0441\u0430\u043c\u0430\u0440\u0430", "Europe/Samara");
        CITIES.put("\u0435\u043a\u0430\u0442\u0435\u0440\u0438\u043d\u0431\u0443\u0440\u0433", "Asia/Yekaterinburg");
        CITIES.put("\u0435\u043a\u0431", "Asia/Yekaterinburg");
        CITIES.put("\u043e\u043c\u0441\u043a", "Asia/Omsk");
        CITIES.put("\u043d\u043e\u0432\u043e\u0441\u0438\u0431\u0438\u0440\u0441\u043a", "Asia/Novosibirsk");
        CITIES.put("\u043d\u0441\u043a", "Asia/Novosibirsk");
        CITIES.put("\u043a\u0440\u0430\u0441\u043d\u043e\u044f\u0440\u0441\u043a", "Asia/Krasnoyarsk");
        CITIES.put("\u0438\u0440\u043a\u0443\u0442\u0441\u043a", "Asia/Irkutsk");
        CITIES.put("\u0432\u043b\u0430\u0434\u0438\u0432\u043e\u0441\u0442\u043e\u043a", "Asia/Vladivostok");
        CITIES.put("\u0445\u0430\u0431\u0430\u0440\u043e\u0432\u0441\u043a", "Asia/Vladivostok");
        CITIES.put("\u043c\u0438\u043d\u0441\u043a", "Europe/Minsk");
        CITIES.put("kyiv", "Europe/Kyiv");
        CITIES.put("kiev", "Europe/Kyiv");
        CITIES.put("\u043a\u0438\u0435\u0432", "Europe/Kyiv");
        CITIES.put("\u0431\u0435\u0440\u043b\u0438\u043d", "Europe/Berlin");
        CITIES.put("\u043f\u0430\u0440\u0438\u0436", "Europe/Paris");
        CITIES.put("\u0432\u0430\u0440\u0448\u0430\u0432\u0430", "Europe/Warsaw");
        CITIES.put("\u043f\u0440\u0430\u0433\u0430", "Europe/Prague");
        CITIES.put("\u0440\u0438\u043c", "Europe/Rome");
        CITIES.put("\u043c\u0430\u0434\u0440\u0438\u0434", "Europe/Madrid");
        CITIES.put("\u0430\u043c\u0441\u0442\u0435\u0440\u0434\u0430\u043c", "Europe/Amsterdam");
        CITIES.put("\u0441\u0442\u0430\u043c\u0431\u0443\u043b", "Europe/Istanbul");
        CITIES.put("\u0442\u0431\u0438\u043b\u0438\u0441\u0438", "Asia/Tbilisi");
        CITIES.put("\u0435\u0440\u0435\u0432\u0430\u043d", "Asia/Yerevan");
        CITIES.put("\u0431\u0430\u043a\u0443", "Asia/Baku");
        CITIES.put("\u0430\u043b\u043c\u0430\u0442\u044b", "Asia/Almaty");
        CITIES.put("astana", "Asia/Almaty");
        CITIES.put("\u0430\u0441\u0442\u0430\u043d\u0430", "Asia/Almaty");
        CITIES.put("\u0442\u0430\u0448\u043a\u0435\u043d\u0442", "Asia/Tashkent");
        CITIES.put("\u0431\u0438\u0448\u043a\u0435\u043a", "Asia/Bishkek");
        CITIES.put("\u0434\u0443\u0431\u0430\u0439", "Asia/Dubai");
        CITIES.put("tokyo", "Asia/Tokyo");
        CITIES.put("\u0442\u043e\u043a\u0438\u043e", "Asia/Tokyo");
        CITIES.put("beijing", "Asia/Shanghai");
        CITIES.put("\u043f\u0435\u043a\u0438\u043d", "Asia/Shanghai");
        CITIES.put("\u0448\u0430\u043d\u0445\u0430\u0439", "Asia/Shanghai");
        CITIES.put("\u0441\u0435\u0443\u043b", "Asia/Seoul");
        CITIES.put("\u0441\u0438\u043d\u0433\u0430\u043f\u0443\u0440", "Asia/Singapore");
        CITIES.put("\u0431\u0430\u043d\u0433\u043a\u043e\u043a", "Asia/Bangkok");
        CITIES.put("delhi", "Asia/Kolkata");
        CITIES.put("mumbai", "Asia/Kolkata");
        CITIES.put("\u0434\u0435\u043b\u0438", "Asia/Kolkata");
        CITIES.put("\u0441\u0438\u0434\u043d\u0435\u0439", "Australia/Sydney");
        CITIES.put("\u043a\u0430\u0438\u0440", "Africa/Cairo");
        final Object[][] abbr = {
            {"utc", 0}, {"gmt", 0}, {"wet", 0}, {"west", 3600}, {"bst", 3600}, {"cet", 3600}, {"cest", 7200},
            {"eet", 7200}, {"eest", 10800}, {"msk", 10800}, {"\u043c\u0441\u043a", 10800}, {"ist", 19800},
            {"jst", 32400}, {"kst", 32400}, {"aest", 36000}, {"aedt", 39600}, {"est", -18000}, {"edt", -14400},
            {"cst", -21600}, {"cdt", -18000}, {"mst", -25200}, {"mdt", -21600}, {"pst", -28800}, {"pdt", -25200},
            {"akst", -32400}, {"akdt", -28800}, {"hst", -36000},
        };
        for (Object[] a : abbr) {
            ABBR.put((String) a[0], (Integer) a[1]);
        }
    }

    private static final String ZONE = "([a-z\\u0430-\\u044f0-9_/+:\\s-]+)";
    private static final Pattern NOW_IN = Pattern.compile("^(?:now\\s+in|time\\s+in|\\u0441\\u0435\\u0439\\u0447\\u0430\\u0441\\s+\\u0432|\\u0432\\u0440\\u0435\\u043c\\u044f\\s+\\u0432)\\s+" + ZONE + "$");
    private static final Pattern CONVERT = Pattern.compile("^(\\d{1,2}(?::\\d{2})?)\\s*(am|pm)?\\s*([a-z\\u0430-\\u044f0-9_/+:\\s-]+?)\\s+(?:to|\\u0432)\\s+" + ZONE + "$");
    private static final Pattern TIME_IN = Pattern.compile("^(\\d{1,2}(?::\\d{2})?)\\s*(am|pm)?\\s+(?:in|\\u0432)\\s+" + ZONE + "$");
    private static final Pattern AMPM = Pattern.compile("^(\\d{1,2}(?::\\d{2})?)\\s*(am|pm)?\\s*([a-z\\u0430-\\u044f]+(?:[+-]\\d{1,2}(?::?\\d{2})?)?)$");
    private static final Pattern OFFSET = Pattern.compile("^(?:utc|gmt)([+-])(\\d{1,2})(?::?(\\d{2}))?$");

    private OxTimeZones() {
    }

    private static TimeZone fixed(int seconds) {
        final int abs = Math.abs(seconds) / 60;
        return TimeZone.getTimeZone(String.format(Locale.ROOT, "GMT%s%02d:%02d", seconds < 0 ? "-" : "+", abs / 60, abs % 60));
    }

    private static TimeZone iana(String id) {
        for (String known : TimeZone.getAvailableIDs()) {
            if (known.equalsIgnoreCase(id)) {
                return TimeZone.getTimeZone(known);
            }
        }
        if ("europe/kyiv".equalsIgnoreCase(id)) {
            return TimeZone.getTimeZone("Europe/Kiev");
        }
        return null;
    }

    private static TimeZone alias(String name) {
        final String id = CITIES.get(name);
        return id != null ? iana(id) : null;
    }

    private static TimeZone city(String raw) {
        final String clean = raw.trim().toLowerCase(Locale.ROOT);
        if (clean.isEmpty()) {
            return null;
        }
        TimeZone tz = iana(raw.trim());
        if (tz != null) {
            return tz;
        }
        if ((tz = alias(clean)) != null) {
            return tz;
        }
        if (clean.endsWith("\u0435") && clean.length() > 3) {
            final String stem = clean.substring(0, clean.length() - 1);
            if ((tz = alias(stem)) != null || (tz = alias(stem + "\u0430")) != null || (tz = alias(stem + "\u0439")) != null) {
                return tz;
            }
        }
        final String normalized = clean.replace(' ', '_');
        for (String id : TimeZone.getAvailableIDs()) {
            final String lowerId = id.toLowerCase(Locale.ROOT);
            final int slash = lowerId.lastIndexOf('/');
            if (lowerId.equals(normalized) || slash >= 0 && lowerId.substring(slash + 1).equals(normalized)) {
                return TimeZone.getTimeZone(id);
            }
        }
        return null;
    }

    private static TimeZone zone(String token) {
        final String lower = token.trim().toLowerCase(Locale.ROOT);
        if (lower.isEmpty()) {
            return null;
        }
        final Matcher om = OFFSET.matcher(lower);
        if (om.matches()) {
            final int hours = Integer.parseInt(om.group(2));
            final int mins = om.group(3) == null ? 0 : Integer.parseInt(om.group(3));
            if (hours <= 14 && mins < 60) {
                return fixed(("-".equals(om.group(1)) ? -1 : 1) * (hours * 3600 + mins * 60));
            }
        }
        final Integer abbr = ABBR.get(lower);
        if (abbr != null) {
            return fixed(abbr);
        }
        return city(token);
    }

    private static String label(TimeZone tz, Date at) {
        if ("Europe/Moscow".equals(tz.getID())) {
            return "MSK";
        }
        final int offset = tz.getOffset(at.getTime()) / 1000;
        if (!tz.getID().startsWith("GMT")) {
            final String abbr = tz.getDisplayName(tz.inDaylightTime(at), TimeZone.SHORT, Locale.US);
            if (abbr != null && !abbr.isEmpty() && abbr.length() <= 8 && !abbr.contains(" ") && !abbr.startsWith("GMT")) {
                return abbr;
            }
        }
        final int abs = Math.abs(offset) / 60;
        final String sign = offset >= 0 ? "+" : "-";
        return abs % 60 == 0 ? "UTC" + sign + abs / 60 : String.format(Locale.ROOT, "UTC%s%d:%02d", sign, abs / 60, abs % 60);
    }

    private static String hhmm(Date date, TimeZone tz) {
        final SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.ROOT);
        f.setTimeZone(tz);
        return f.format(date);
    }

    /** Today's moment at h:m in the zone, or null for an invalid time. */
    private static Date at(String time, String ampm, TimeZone tz) {
        final String[] parts = time.split(":");
        int h = Integer.parseInt(parts[0]);
        final int m = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
        if ("pm".equals(ampm) && h < 12) {
            h += 12;
        } else if ("am".equals(ampm) && h == 12) {
            h = 0;
        }
        if (h > 23 || m > 59) {
            return null;
        }
        final Calendar c = Calendar.getInstance(tz);
        c.set(Calendar.HOUR_OF_DAY, h);
        c.set(Calendar.MINUTE, m);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTime();
    }

    static String evaluate(String text) {
        final String lower = text.toLowerCase(Locale.ROOT).trim();
        try {
            Matcher m = NOW_IN.matcher(lower);
            if (m.matches()) {
                final TimeZone tz = zone(m.group(1));
                if (tz != null) {
                    final Date now = new Date();
                    return hhmm(now, tz) + " (" + label(tz, now) + ")";
                }
            }
            m = CONVERT.matcher(lower);
            if (m.matches()) {
                final TimeZone src = zone(m.group(3));
                final TimeZone dst = zone(m.group(4));
                if (src != null && dst != null) {
                    final Date d = at(m.group(1), m.group(2), src);
                    if (d != null) {
                        return hhmm(d, src) + " " + label(src, d) + " (" + hhmm(d, dst) + " " + label(dst, d) + ")";
                    }
                }
            }
            m = TIME_IN.matcher(lower);
            if (m.matches()) {
                final TimeZone src = zone(m.group(3));
                if (src != null) {
                    final Date d = at(m.group(1), m.group(2), src);
                    if (d != null) {
                        final TimeZone local = TimeZone.getDefault();
                        return hhmm(d, src) + " (" + hhmm(d, local) + " " + label(local, d) + ")";
                    }
                }
            }
            m = AMPM.matcher(lower);
            if (m.matches()) {
                final TimeZone src = zone(m.group(3));
                if (src != null) {
                    final Date d = at(m.group(1), m.group(2), src);
                    if (d != null) {
                        final TimeZone local = TimeZone.getDefault();
                        return hhmm(d, src) + " " + label(src, d) + " (" + hhmm(d, local) + " " + label(local, d) + ")";
                    }
                }
            }
        } catch (NumberFormatException ignore) {
        }
        return null;
    }
}
