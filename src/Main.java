public class Main {
    public static void main(String[] args) {
        try {
            run(Options.parse(args));
        } catch (Exception e) {
            System.err.println("Ошибка: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void run(Options options) throws Exception {
        if (options.flag("help")) {
            System.out.println("Main --package ID --repository URL [--direct | --show-config]");
        } else if (options.flag("show-config")) {
            options.print();
        } else {
            NugetRepository repository = new NugetRepository(options.repository());
            Version version = repository.rootVersion(options.packageId(), options.value("version", ""));
            var manifest = repository.manifest(options.packageId(), version);
            manifest.dependencies().forEach(dep -> System.out.println(dep.id() + " " + dep.range()));
        }
    }
}
