import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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

    private static void run(Options options) throws Exception {
        if (options.flag("help")) {
            System.out.println("Main --package ID --repository PATH_OR_URL [--test] [--filter TEXT]");
            System.out.println("[--show-config | --direct | --graph | --reverse] [--ascii] [--no-window]");
            System.out.println("[--version VERSION] [--root ID] [--output FILE.png]");
            return;
        }
        if (options.flag("show-config")) {
            options.print();
            return;
        }
        if (options.flag("reverse")) {
            reverse(options);
            return;
        }
        Source input = load(options, options.packageId());
        if (options.flag("direct")) {
            printDirect(options, input);
            return;
        }
        var graph = Graph.build(input.root(), input.dependencies(), included(options.filter()));
        if (options.flag("graph")) {
            printGraph(graph);
        } else {
            Visualization.show(graph, input.root(), options);
        }
    }

    private static void reverse(Options options) throws Exception {
        Predicate<PackageNode> include = included(options.filter());
        Map<PackageNode, List<PackageNode>> graph;
        if (options.test()) {
            graph = TestRepository.read(Path.of(options.repository()));
        } else {
            String root = options.value("root", "");
            Options.validateId("root", root, false);
            Source source = load(options, root);
            graph = Graph.build(source.root(), source.dependencies(), include);
        }
        if (graph.keySet().stream().noneMatch(node -> node.id().equalsIgnoreCase(options.packageId()))) {
            throw new IllegalArgumentException("Пакет отсутствует в области поиска: " + options.packageId());
        }
        List<PackageNode> result = Graph.dependents(graph, options.packageId(), include);
        System.out.println("Обратные зависимости " + options.packageId());
        if (result.isEmpty()) {
            System.out.println("Зависимые пакеты отсутствуют.");
        }
        result.forEach(node -> System.out.println(node.label()));
    }

    private static Source load(Options options, String packageId) throws Exception {
        if (options.test()) {
            Map<PackageNode, List<PackageNode>> all = TestRepository.read(Path.of(options.repository()));
            PackageNode root = new PackageNode(options.packageId());
            if (!all.containsKey(root)) {
                throw new IllegalArgumentException("Пакет не найден: " + root.id());
            }
            return new Source(root, all::get);
        }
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
            } else if (included(options.filter()).test(new PackageNode(dependency.id()))) {
                Version selected = VersionRange.parse(dependency.range())
                        .select(repository.versions(dependency.id()), dependency.id() + " " + dependency.range());
                nodes.add(new PackageNode(dependency.id().toLowerCase(Locale.ROOT), selected.text()));
            }
        }
        return nodes;
    }

    private static Predicate<PackageNode> included(String filter) {
        String normalized = filter.toLowerCase(Locale.ROOT);
        return node -> normalized.isEmpty() || !node.id().toLowerCase(Locale.ROOT).contains(normalized);
    }

    private static void printDirect(Options options, Source source) throws Exception {
        System.out.println("Прямые зависимости " + source.root().label());
        source.dependencies().of(source.root()).stream().filter(included(options.filter()))
                .forEach(node -> System.out.println(node.label()));
    }

    private static void printGraph(Map<PackageNode, List<PackageNode>> graph) {
        graph.forEach((node, dependencies) -> {
            List<String> children = dependencies.stream().map(PackageNode::label).toList();
            System.out.println(node.label() + ": " + String.join(", ", children));
        });
        Graph.cycles(graph).forEach(edge ->
                System.out.println("Ребро цикла: " + edge.from().label() + " -> " + edge.to().label()));
    }

    private record Source(PackageNode root, Graph.Dependencies dependencies) { }
}
