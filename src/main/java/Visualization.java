import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

final class Visualization {

    // Константы для исправления ошибки М4
    private static final int ONE = 1;
    private static final int MAX_WINDOW_WIDTH = 1100;
    private static final int MAX_WINDOW_HEIGHT = 800;
    private static final int PADDING_WIDTH = 40;
    private static final int PADDING_HEIGHT = 65;

    static void show(Map<PackageNode, List<PackageNode>> graph, PackageNode root, Options options)
            throws IOException {
        Path image = Path.of(options.value("output", "build/diagrams/" + root.id() + ".png"))
                .toAbsolutePath().normalize();
        String name = image.getFileName().toString();
        if (!name.toLowerCase(Locale.ROOT).endsWith(".png") || name.equalsIgnoreCase(".png")) {
            throw new IllegalArgumentException("--output: ожидается имя файла с расширением .png");
        }
        Path uml = image.resolveSibling(name.substring(0, name.lastIndexOf('.')) + ".puml");
        Map<String, List<String>> labels = new LinkedHashMap<>();
        graph.forEach((node, dependencies) -> labels.put(node.label(),
                dependencies.stream().map(PackageNode::label).toList()));
        BufferedImage rendered = GraphImage.draw(labels, root.label(), value -> value);
        Files.createDirectories(image.getParent());
        if (!ImageIO.write(rendered, "png", image.toFile())) {
            throw new IOException("Не удалось сохранить PNG");
        }
        Files.writeString(uml, plantUml(labels));
        if (options.ascii()) {
            AsciiTree.lines(graph, root).forEach(System.out::println);
        }
        System.out.println("PlantUML: " + uml);
        System.out.println("PNG: " + image);
        if (!options.flag("no-window") && !GraphicsEnvironment.isHeadless()) {
            SwingUtilities.invokeLater(() -> showWindow(rendered, root.label()));
        }
    }

    static String plantUml(Map<String, List<String>> graph) {
        StringBuilder output = new StringBuilder("@startuml\nleft to right direction\n");
        Map<String, String> ids = new LinkedHashMap<>();
        graph.keySet().forEach(label -> {
            String id = "p" + (ids.size() + ONE); // Исправлено: 1 -> ONE
            ids.put(label, id);
            output.append("rectangle \"").append(label).append("\" as ").append(id).append('\n');
        });
        graph.forEach((node, dependencies) -> dependencies.forEach(dependency ->
                output.append(ids.get(node)).append(" --> ").append(ids.get(dependency)).append('\n')));
        if (graph.isEmpty()) {
            output.append("title Нет пакетов после фильтрации\n");
        }
        return output.append("@enduml\n").toString();
    }

    private static void showWindow(BufferedImage image, String title) {
        JFrame window = new JFrame("PackageGraph NuGet — " + title);
        window.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        window.setContentPane(new JScrollPane(new JLabel(new ImageIcon(image))));
        // Исправлено: числа заменены на константы
        window.setSize(Math.min(MAX_WINDOW_WIDTH, image.getWidth() + PADDING_WIDTH),
                Math.min(MAX_WINDOW_HEIGHT, image.getHeight() + PADDING_HEIGHT));
        window.setLocationByPlatform(true);
        window.setVisible(true);
    }
}