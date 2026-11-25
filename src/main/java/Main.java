import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

public class Main {
    public static void main(String[] args) {
        try {
            run(Options.parse(args));
        } catch (Exception e) {
            System.err.println("Ошибка: " + e.getMessage());
            System.exit(1);
        }
    }

    static void run(Options options) throws Exception {
        if (options.flag("help")) {
            System.out.println("Main --package ID --repository PATH_OR_URL [--test] [--filter TEXT]");
            return;
        }
        if (options.flag("show-config")) {
            options.print();
            return;
        }

        Source input = load(options, options.packageId());
        if (options.flag("direct")) {
            printDirect(options, input);
            return;
        }
        System.out.println("Получение данных завершено.");
    }

    private static Source load(Options options, String packageId) throws Exception {
        NugetRepository repository = new NugetRepository(options.repository());
        String id = packageId.toLowerCase(Locale.ROOT);
        Version version = repository.rootVersion(id, options.value("version", ""));
        return new Source(new PackageNode(id, version.text()), node -> readNugetChildren(repository, node, options));
    }

    private static List<PackageNode> readNugetChildren(
            NugetRepository repository, PackageNode node, Options options) throws Exception {
        var manifest = repository.manifest(node.id(), Version.parse(node.version()));
        List<PackageNode> nodes = new ArrayList<>();
        for (Nuspec.Dependency dependency : manifest.dependencies()) {
            if (options.flag("direct")) {
                nodes.add(new PackageNode(dependency.id(), dependency.range()));
            }
        }
        return nodes;
    }

    private static void printDirect(Options options, Source source) throws Exception {
        System.out.println("Прямые зависимости " + source.root().label());
        source.dependencies().of(source.root())
                .forEach(node -> System.out.println(node.label()));
    }

    private record Source(PackageNode root, Graph.Dependencies dependencies) { }
}