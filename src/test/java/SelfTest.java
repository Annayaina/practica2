import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

class SelfTest {
    private static final Path FIXTURES = Path.of("tests/nuget");
    private static final List<String> PACKAGES = List.of("App", "Text", "IO", "Core");

    // Константы для исправления ошибки М4
    private static final int EXPECTED_GRAPH_SIZE = 4;
    private static final int HTTP_OK = 200;
    private static final int SERVER_STOP_DELAY = 0;
    private static final int RANDOM_PORT = 0;

    public static void main(String[] args) throws Exception {
        testCli();
        testGraph();
        testVersionRanges();
        if (List.of(args).contains("--http")) {
            testNuget(Path.of("build/demo"));
        }
        System.out.println("SelfTest OK");
    }

    static void testCli() {
        String[] valid = {"--package", "A", "--repository", "tests/graph.txt", "--test", "--ascii", "--filter=C"};
        Options options = Options.parse(valid);
        require(options.test() && options.ascii() && options.filter().equals("C"), "options");
        rejects("--package=lower", "--repository=tests/graph.txt", "--test");
        rejects("--package=A", "--repository=tests/missing.txt", "--test");
        rejects("--package=A", "--repository=tests/graph.txt", "--test=wrong");
        rejects("--package=A", "--repository=tests/graph.txt", "--test", "--ascii=wrong");
        rejects("--package=A", "--repository=tests/graph.txt", "--test", "--filter");
    }

    private static void rejects(String... args) {
        try {
            Options.parse(args);
        } catch (IllegalArgumentException e) {
            return;
        }
        throw new AssertionError("Invalid configuration accepted");
    }

    static void testGraph() throws Exception {
        var all = TestRepository.read(Path.of("tests/graph.txt"));
        PackageNode a = new PackageNode("A");
        PackageNode c = new PackageNode("C");
        PackageNode d = new PackageNode("D");
        var reachable = Graph.build(a, all::get, node -> true);
        // Исправлено: 4 -> EXPECTED_GRAPH_SIZE
        require(reachable.size() == EXPECTED_GRAPH_SIZE, "DFS reachability");
        require(Graph.cycles(reachable).equals(List.of(new Graph.Edge(d, a))), "cycle");
        var ascii = AsciiTree.lines(reachable, a);
        require(ascii.contains("|       \\-- A [cycle]"), "ASCII cycle");
        require(ascii.contains("    \\-- D [seen]"), "ASCII shared node");
        var filtered = Graph.build(a, all::get, node -> !node.equals(c));
        require(!filtered.containsKey(c), "filter");
        require(Set.copyOf(Graph.dependents(all, "D", node -> true)).equals(Set.of(a, c, new PackageNode("B"))),
                "reverse dependencies");
        require(Graph.dependents(all, "E", node -> true).isEmpty(), "isolated package");
        require(Visualization.plantUml(Map.of("A", List.of("A"))).contains("p1 --> p1"), "PlantUML");
    }

    static void testVersionRanges() {
        var versions = List.of("1.1.0", "1.2.5", "1.2.2", "2.0.0", "2.0.1-beta").stream()
                .map(Version::parse).toList();
        require(VersionRange.parse("[1.2,2.0)").select(versions, "demo").text().equals("1.2.2"), "interval");
        require(VersionRange.parse("1.2.*").select(versions, "demo").text().equals("1.2.5"), "floating");
        require(VersionRange.parse("*").select(versions, "demo").text().equals("2.0.0"), "stable");
    }

    static void testNuget(Path outputDir) throws Exception {
        // Исправлено: 0 -> RANDOM_PORT
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", RANDOM_PORT), 0);
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        server.createContext("/v3/index.json", exchange -> write(exchange, """
                {"resources":[{"@type":"PackageBaseAddress/3.0.0","@id":"%s/flat/"}]}
                """.formatted(base)));
        for (String name : PACKAGES) {
            String id = "practice27." + name.toLowerCase(Locale.ROOT);
            server.createContext("/flat/" + id + "/index.json", exchange -> write(exchange, """
                    {"versions":["1.0.0"]}
                    """));
            String path = "/flat/" + id + "/1.0.0/" + id + ".nuspec";
            String manifest = Files.readString(FIXTURES.resolve("Practice27." + name + ".nuspec"));
            server.createContext(path, exchange -> write(exchange, manifest));
        }
        server.start();
        try {
            String[] roots = {"App", "Text", "IO"};
            for (String root : roots) {
                Path output = outputDir.resolve(root + ".png");
                Main.run(Options.parse(new String[] {"--package", "Practice27." + root,
                        "--repository", base + "/v3/index.json", "--ascii", "--no-window",
                        "--output", output.toString()}));
                require(Files.size(output) > 0, "PNG " + root);
                require(Files.readString(outputDir.resolve(root + ".puml")).endsWith("@enduml\n"),
                        "PlantUML " + root);
            }
        } finally {
            // Исправлено: 0 -> SERVER_STOP_DELAY
            server.stop(SERVER_STOP_DELAY);
        }
    }

    private static void write(HttpExchange exchange, String content) throws IOException {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        // Исправлено: 200 -> HTTP_OK
        exchange.sendResponseHeaders(HTTP_OK, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    private static void require(boolean condition, String label) {
        if (!condition) {
            throw new AssertionError(label);
        }
    }
}