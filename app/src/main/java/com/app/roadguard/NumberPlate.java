package com.app.roadguard;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Helps with vehicle number plates. Every form uses the same three methods. */
public class NumberPlate {

    // Normal Indian plate, e.g. GJ01AB1234 = state (GJ) + district (01) + series (AB) + number (1234)
    private static final Pattern NORMAL = Pattern.compile("^([A-Z]{2})([0-9]{1,2})([A-Z]{0,3})([0-9]{4})$");

    // Bharat series plate, e.g. 22BH1234AA
    private static final Pattern BH = Pattern.compile("^([0-9]{2})(BH)([0-9]{4})([A-Z]{1,2})$");

    // What the user typed -> what we save.  "gj 01-ab 1234"  ->  "GJ01AB1234"
    public static String clean(String text) {
        if (text == null) {
            return "";
        }
        return text.toUpperCase().replaceAll("[^A-Z0-9]", "");
    }

    // Is this (cleaned) text a real-looking number plate?
    public static boolean isValid(String clean) {
        return NORMAL.matcher(clean).matches() || BH.matcher(clean).matches();
    }

    // What we show on screen.  "GJ01AB1234"  ->  "GJ 01 AB 1234"
    public static String format(String text) {
        String clean = clean(text);

        Matcher normal = NORMAL.matcher(clean);
        if (normal.matches()) {
            String result = normal.group(1) + " " + normal.group(2) + " ";
            if (!normal.group(3).isEmpty()) {
                result = result + normal.group(3) + " ";
            }
            return result + normal.group(4);
        }

        Matcher bh = BH.matcher(clean);
        if (bh.matches()) {
            return bh.group(1) + " " + bh.group(2) + " " + bh.group(3) + " " + bh.group(4);
        }

        return clean;   // unknown format: show it as it is
    }
}