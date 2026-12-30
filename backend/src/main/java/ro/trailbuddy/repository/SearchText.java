package ro.trailbuddy.repository;

import java.text.Normalizer;
import java.util.Locale;

/** Lets people type "balea" and find "Bâlea". */
public final class SearchText {

    /** SQL side: wrap a column as {@code lower(translate(column, FROM, TO))}. */
    public static final String FROM = "ăâîșşțţĂÂÎȘŞȚŢ";
    public static final String TO = "aaissttAAISSTT";

    private SearchText() {}

    /** LIKE pattern for "contains", without diacritics or upper case, and with wildcards escaped by '!'. */
    public static String pattern(String text) {
        String plain = Normalizer.normalize(text.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return "%" + plain.toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
    }
}
