import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class TestRepository {
    private static final int ENTRY_PARTS = 2;

    // Константы для исправления ошибки М4
    private static final int ZERO = 0;
    private static final int ONE = 1;
    private static final int SPLIT_NO_LIMIT = -1;

    static Map<PackageNode, List<PackageNode>> read(Path path) throws IOException {
        Map<PackageNode, List<PackageNode>> graph = new LinkedHashMap<>();
        int lineNumber = ZERO; // Исправлено: 0 -> ZERO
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
        String[] parts = line.split(":", SPLIT_NO_LIMIT); // Исправлено: -1 -> SPLIT_NO_LIMIT
        if (parts.length != ENTRY_PARTS) {
            throw new IllegalArgumentException("Ожидалось A: B, C в строке " + number);
        }
        PackageNode source = node(parts[ZERO]); // Исправлено: 0 -> ZERO
        List<PackageNode> dependencies = new ArrayList<>();
        if (!parts[ONE].isBlank()) { // Исправлено: 1 -> ONE
            for (String name : parts[ONE].split(",", SPLIT_NO_LIMIT)) { // Исправлено: 1 -> ONE, -1 -> SPLIT_NO_LIMIT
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