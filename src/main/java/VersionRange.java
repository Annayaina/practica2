import java.util.Comparator;
import java.util.List;

record VersionRange(Version lower, boolean includeLower, Version upper, boolean includeUpper, String floating) {
    static VersionRange parse(String requirement) {
        String value = requirement.strip();
        if (value.matches("(?:[0-9]+\\.){0,3}\\*")) {
            return new VersionRange(null, false, null, false, value.substring(0, value.length() - 1));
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
        String[] bounds = value.substring(1, value.length() - 1).split(",", -1);
        if (bounds.length == 1 && value.startsWith("[") && value.endsWith("]")) {
            Version exact = Version.parse(bounds[0]);
            return new VersionRange(exact, true, exact, true, null);
        }
        if (bounds.length != 2) {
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
        return comparison > 0 || (inclusive && comparison == 0);
    }

    private boolean allowsPrerelease() {
        return (lower != null && !lower.stable()) || (upper != null && !upper.stable());
    }
}
