import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

final class Graph {
    @FunctionalInterface
    interface Dependencies {
        List<PackageNode> of(PackageNode node) throws Exception;
    }

    record Edge(PackageNode from, PackageNode to) { }
    private record Frame(PackageNode node, Iterator<PackageNode> dependencies) { }

    /** Visits each included package-version once using an explicit DFS stack. */
    static Map<PackageNode, List<PackageNode>> build(
            PackageNode root, Dependencies source, Predicate<PackageNode> include) throws Exception {
        Map<PackageNode, List<PackageNode>> result = new LinkedHashMap<>();
        Deque<PackageNode> pending = new ArrayDeque<>();
        if (include.test(root)) {
            pending.push(root);
        }
        while (!pending.isEmpty()) {
            PackageNode current = pending.pop();
            if (result.containsKey(current)) {
                continue;
            }
            List<PackageNode> children = source.of(current).stream().filter(include).distinct().toList();
            result.put(current, children);
            for (int i = children.size() - 1; i >= 0; i--) {
                pending.push(children.get(i));
            }
        }
        return result;
    }

    /** Reverses every edge and runs the same DFS from each matching package version. */
    static List<PackageNode> dependents(Map<PackageNode, List<PackageNode>> graph,
            String id, Predicate<PackageNode> include) throws Exception {
        Map<PackageNode, List<PackageNode>> reversed = new LinkedHashMap<>();
        graph.keySet().forEach(node -> reversed.put(node, new ArrayList<>()));
        graph.forEach((parent, children) -> children.forEach(child -> reversed.get(child).add(parent)));
        Set<PackageNode> result = new LinkedHashSet<>();
        for (PackageNode target : reversed.keySet()) {
            if (target.id().equalsIgnoreCase(id)) {
                result.addAll(build(target, reversed::get, include).keySet());
            }
        }
        result.removeIf(node -> node.id().equalsIgnoreCase(id));
        return List.copyOf(result);
    }

    /** Finds DFS back edges, including self-loops, without recursion. */
    static List<Edge> cycles(Map<PackageNode, List<PackageNode>> graph) {
        List<Edge> cycles = new ArrayList<>();
        Set<PackageNode> seen = new HashSet<>();
        Set<PackageNode> active = new HashSet<>();
        Deque<Frame> stack = new ArrayDeque<>();
        for (PackageNode root : graph.keySet()) {
            if (seen.add(root)) {
                pushFrame(stack, active, graph, root);
                scanCycleBranch(graph, seen, active, stack, cycles);
            }
        }
        return List.copyOf(cycles);
    }

    private static void scanCycleBranch(Map<PackageNode, List<PackageNode>> graph,
            Set<PackageNode> seen, Set<PackageNode> active, Deque<Frame> stack, List<Edge> cycles) {
        while (!stack.isEmpty()) {
            Frame frame = stack.peek();
            if (!frame.dependencies().hasNext()) {
                active.remove(stack.pop().node());
                continue;
            }
            PackageNode child = frame.dependencies().next();
            if (active.contains(child)) {
                cycles.add(new Edge(frame.node(), child));
            } else if (seen.add(child)) {
                pushFrame(stack, active, graph, child);
            }
        }
    }

    private static void pushFrame(Deque<Frame> stack, Set<PackageNode> active,
            Map<PackageNode, List<PackageNode>> graph, PackageNode node) {
        active.add(node);
        stack.push(new Frame(node, graph.get(node).iterator()));
    }
}
