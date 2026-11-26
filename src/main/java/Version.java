import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

record Version(String text, List<BigInteger> numbers, List<String> prerelease)
        implements Comparable<Version> {
    private static final Pattern FORMAT = Pattern.compile(
            "([0-9]+(?:\\.[0-9]+){0,3})(?:-([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?(?:\\+[0-9A-Za-z.-]+)?");
    private static final int NUMERIC_COMPONENTS = 4;

    // Константа для исправления ошибки М4
    private static final int ZERO = 0;

    static Version parse(String text) {
        var match = FORMAT.matcher(text.strip());
        if (!match.matches()) {
            throw new IllegalArgumentException("Некорректная версия NuGet: " + text);
        }
        List<BigInteger> parts = new ArrayList<>();
        for (String part : match.group(1).split("\\.")) {
            parts.add(new BigInteger(part));
        }
        while (parts.size() < NUMERIC_COMPONENTS) {
            parts.add(BigInteger.ZERO);
        }

        String suffix = match.group(2);
        List<String> prerelease = suffix == null ? List.of() : List.of(suffix.toLowerCase(Locale.ROOT).split("\\."));
        return new Version(text.strip(), List.copyOf(parts), prerelease);
    }

    boolean stable() {
        return prerelease.isEmpty();
    }

    @Override
    public int compareTo(Version other) {
        for (int i = ZERO; i < NUMERIC_COMPONENTS; i++) { // Исправлено: 0 -> ZERO
            int comparison = numbers.get(i).compareTo(other.numbers.get(i));
            if (comparison != ZERO) { // Исправлено: 0 -> ZERO
                return comparison;
            }
        }
        if (stable() || other.stable()) {
            return Boolean.compare(stable(), other.stable());
        }
        for (int i = ZERO; i < Math.min(prerelease.size(), other.prerelease.size()); i++) { // Исправлено: 0 -> ZERO
            int comparison = compareIdentifier(prerelease.get(i), other.prerelease.get(i));
            if (comparison != ZERO) { // Исправлено: 0 -> ZERO
                return comparison;
            }
        }
        return Integer.compare(prerelease.size(), other.prerelease.size());
    }

    private static int compareIdentifier(String first, String second) {
        boolean firstNumeric = first.matches("[0-9]+");
        boolean secondNumeric = second.matches("[0-9]+");
        if (firstNumeric && secondNumeric) {
            return new BigInteger(first).compareTo(new BigInteger(second));
        }
        return firstNumeric == secondNumeric ? first.compareTo(second) : Boolean.compare(secondNumeric, firstNumeric);
    }
}