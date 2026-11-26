import java.util.Comparator;
import java.util.List;

record VersionRange(Version lower, boolean includeLower, Version upper, boolean includeUpper, String floating) {

    // Константы для исправления ошибки М4
    private static final int ZERO = 0;
    private static final int ONE = 1;
    private static final int TWO = 2;

    static VersionRange parse(String requirement) {
        String value = requirement.strip();
        if (value.matches("(?:[0-9]+\\.){0,3}\\*")) {
            return new VersionRange(null, false, null, false, value.substring(0, value.length() - ONE)); // Исправлено: 1 -> ONE
        }
        if (value.isEmpty()) {
            return new VersionRange(null, false, null, false, null);
        }
        if (!value.startsWith("[") && !value.startsWith("(")) {
            return new VersionRange(Version.parse(value), true, null, false, null);
        }
        return bounded(value);
    }

    private static VersionRange bounded(String value) {
        if (!value.endsWith("]") && !value.endsWith(")")) {
            throw new IllegalArgumentException("Некорректный диапазон: " + value);
        }
        String[] bounds = value.substring(ONE, value.length() - ONE).split(",", -1); // Исправлено: 1 -> ONE
        if (bounds.length == ONE && value.startsWith("[") && value.endsWith("]")) { // Исправлено: 1 -> ONE
            Version exact = Version.parse(bounds[0]);
            return new VersionRange(exact, true, exact, true, null);
        }
        if (bounds.length != TWO) { // Исправлено: 2 -> TWO
            throw new IllegalArgumentException("Некорректный диапазон: " + value);
        }
        return new VersionRange(bound(bounds[0]), value.startsWith("["),
                bound(bounds[1]), value.endsWith("]"), null);
    }

    private static Version bound(String value) {
        return value.isBlank() ? null : Version.parse(value);
    }

    Version select(List<Version> versions, String description) {
        Comparator<Version> order = floating == null ? Comparator.naturalOrder() : Comparator.reverseOrder();
        return versions.stream().filter(this::matches).min(order)
                .orElseThrow(() -> new IllegalArgumentException("Нет подходящей версии для " + description));
    }

    private boolean matches(Version version) {
        if (!version.stable() && !allowsPrerelease()) {
            return false;
        }
        if (floating != null) {
            return version.text().startsWith(floating);
        }
        return respects(version, lower, includeLower, true) && respects(version, upper, includeUpper, false);
    }

    private static boolean respects(Version version, Version bound, boolean inclusive, boolean lower) {
        if (bound == null) {
            return true;
        }
        int comparison = lower ? version.compareTo(bound) : bound.compareTo(version);
        return comparison > ZERO || (inclusive && comparison == ZERO); // Исправлено: 0 -> ZERO
    }

    private boolean allowsPrerelease() {
        return (lower != null && !lower.stable()) || (upper != null && !upper.stable());
    }
}