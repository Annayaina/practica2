import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class TestRepository {
    private static final int ENTRY_PARTS = 2;

    static Map<PackageNode, List<PackageNode>> read(Path path) throws IOException {
        Map<PackageNode, List<PackageNode>> graph = new LinkedHashMap<>();
        int lineNumber = 0;
        for (String line : Files.readAllLines(path)) {
            lineNumber++;
            if (!line.isBlank()) {
                addLine(graph, line, lineNumber);
            }
        }
        for (List<PackageNode> dependencies : graph.values()) {
            for (PackageNode dependency : dependencies) {
                if (!graph.containsKey(dependency)) {
                    throw new IllegalArgumentException("Не объявлен пакет " + dependency.id());
                }
            }
        }
        return graph;
    }

    private static void addLine(Map<PackageNode, List<PackageNode>> graph, String line, int number) {
        String[] parts = line.split(":", -1);
        if (parts.length != ENTRY_PARTS) {
            throw new IllegalArgumentException("Ожидалось A: B, C в строке " + number);
        }
        PackageNode source = node(parts[0]);
        List<PackageNode> dependencies = new ArrayList<>();
        if (!parts[1].isBlank()) {
            for (String name : parts[1].split(",", -1)) {
                dependencies.add(node(name));
            }
        }
        if (graph.putIfAbsent(source, dependencies.stream().distinct().toList()) != null) {
            throw new IllegalArgumentException("Пакет объявлен дважды: " + source.id());
        }
    }

    private static PackageNode node(String text) {
        String id = text.strip();
        Options.validateId("package", id, true);
        return new PackageNode(id);
    }
}
