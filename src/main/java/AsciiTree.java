import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class AsciiTree {

    private static final int ZERO = 0;
    private static final int ONE = 1;

    private record Line(PackageNode node, String prefix, boolean last, boolean exit) { }

    static List<String> lines(Map<PackageNode, List<PackageNode>> graph, PackageNode root) {
        if (graph.isEmpty()) {
            return List.of("(empty)");
        }
        List<String> result = new ArrayList<>();
        result.add(root.label());
        Set<PackageNode> active = new HashSet<>();
        Set<PackageNode> seen = new HashSet<>();
        Deque<Line> pending = new ArrayDeque<>();
        seen.add(root);
        expand(root, "", graph, active, pending);
        while (!pending.isEmpty()) {
            Line item = pending.pop();
            if (item.exit()) {
                active.remove(item.node());
                continue;
            }
            String branch = item.prefix() + (item.last() ? "\\-- " : "+-- ") + item.node().label();
            if (active.contains(item.node())) {
                result.add(branch + " [cycle]");
            } else if (!seen.add(item.node())) {
                result.add(branch + " [seen]");
            } else {
                result.add(branch);
                String prefix = item.prefix() + (item.last() ? "    " : "|   ");
                expand(item.node(), prefix, graph, active, pending);
            }
        }
        return List.copyOf(result);
    }

    private static void expand(PackageNode node, String prefix, Map<PackageNode, List<PackageNode>> graph,
                               Set<PackageNode> active, Deque<Line> pending) {
        active.add(node);
        pending.push(new Line(node, "", false, true));
        List<PackageNode> children = graph.get(node);


        for (int i = children.size() - ONE; i >= ZERO; i--) {
            pending.push(new Line(children.get(i), prefix, i == children.size() - ONE, false));
        }
    }
}