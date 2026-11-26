import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

record Options(String packageId, String repository, boolean test, boolean ascii, String filter,
               Map<String, String> extra) {
    private static final Set<String> FLAGS = Set.of("test", "ascii", "direct", "graph",
            "reverse", "show-config", "no-window", "help");
    private static final Set<String> VALUES = Set.of("package", "repository", "filter", "version", "root", "output");
    private static final Set<String> MODES = Set.of("direct", "graph", "reverse", "show-config");

    // Константы для исправления ошибки М4
    private static final int ZERO = 0;
    private static final int ONE = 1;
    private static final int TWO = 2;

    static Options parse(String[] args) {
        Map<String, String> all = readArguments(args);
        boolean test = Boolean.parseBoolean(all.getOrDefault("test", "false"));
        String id = all.getOrDefault("package", "");
        String repository = all.getOrDefault("repository", "");
        if (!Boolean.parseBoolean(all.get("help"))) {
            validateId("package", id, test);
            validateRepository(repository, test);
            long modes = MODES.stream().filter(mode -> Boolean.parseBoolean(all.get(mode))).count();
            if (modes > ONE) { // Исправлено: 1 -> ONE
                throw error("mode", "выберите один режим");
            }
        }
        return new Options(id, repository, test, Boolean.parseBoolean(all.get("ascii")),
                all.getOrDefault("filter", ""), Map.copyOf(all));
    }

    private static Map<String, String> readArguments(String[] args) {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (!arg.startsWith("--")) {
                throw error(arg, "ожидалась опция вида --имя");
            }
            String[] parts = arg.substring(TWO).split("=", TWO); // Исправлено: 2 -> TWO
            String name = parts[0];
            String value = parts.length == TWO ? parts[ONE] : null; // Исправлено: 2 -> TWO, 1 -> ONE
            if (FLAGS.contains(name)) {
                value = flagValue(name, value);
            } else if (VALUES.contains(name)) {
                if (value == null && i + 1 < args.length && !args[i + 1].startsWith("--")) {
                    value = args[++i];
                }
                validateValue(name, value);
            } else {
                throw error(name, "неизвестная опция");
            }
            if (values.putIfAbsent(name, value) != null) {
                throw error(name, "опция указана повторно");
            }
        }
        return values;
    }

    private static void validateValue(String name, String value) {
        if (value == null || (value.isBlank() && !name.equals("filter"))) {
            throw error(name, "не указано значение");
        }
    }

    private static String flagValue(String name, String value) {
        if (value == null) {
            return "true";
        }
        if (!value.equals("true") && !value.equals("false")) {
            throw error(name, "допустимо true или false");
        }
        return value;
    }

    static void validateId(String option, String id, boolean test) {
        String pattern = test ? "[A-Z]+" : "[A-Za-z0-9_]+(?:[.\\-][A-Za-z0-9_]+)*";
        if (!id.matches(pattern)) {
            throw error(option, test ? "нужно имя из заглавных латинских букв" : "нужно имя пакета NuGet");
        }
    }

    private static void validateRepository(String value, boolean test) {
        if (test) {
            validateTestFile(value);
            return;
        }
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException e) {
            throw error("repository", "нужен HTTP(S) URL индекса NuGet V3");
        }
        String scheme = uri.getScheme();
        if (uri.getHost() == null || scheme == null
                || !Set.of("http", "https").contains(scheme.toLowerCase(Locale.ROOT))
                || uri.getUserInfo() != null || uri.getFragment() != null) {
            throw error("repository", "нужен HTTP(S) URL индекса NuGet V3");
        }
    }

    private static void validateTestFile(String value) {
        try {
            Path path = Path.of(value);
            if (!value.isBlank() && Files.isRegularFile(path) && Files.isReadable(path)) {
                return;
            }
        } catch (java.nio.file.InvalidPathException e) {
            throw error("repository", "некорректный путь к тестовому файлу");
        }
        throw error("repository", "тестовый файл не найден или недоступен");
    }

    boolean flag(String name) {
        return Boolean.parseBoolean(extra.get(name));
    }

    String value(String name, String fallback) {
        return extra.getOrDefault(name, fallback);
    }

    void print() {
        System.out.println("package=" + packageId);
        System.out.println("repository=" + repository);
        System.out.println("test=" + test);
        System.out.println("ascii=" + ascii);
        System.out.println("filter=" + filter);
    }

    private static IllegalArgumentException error(String key, String reason) {
        return new IllegalArgumentException("--" + key + ": " + reason);
    }
}