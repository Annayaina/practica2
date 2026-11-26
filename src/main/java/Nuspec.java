import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

final class Nuspec {
    private static final Pattern FRAMEWORK = Pattern.compile(
            "^(netstandard|netcoreapp|net)([0-9]+)\\.([0-9]+)$");

    // Исправление ошибки М4: добавляем константы вместо чисел
    private static final int NOT_FOUND = -1;
    private static final int FOUND = 0;
    private static final int MIN_SCORE = 0;

    private static final int NET_8 = 800;
    private static final int NET_5 = 500;
    private static final int CORE_3_1 = 301;
    private static final int STANDARD_2_1 = 201;

    record Dependency(String id, String range) {}
    record Manifest(String id, Version version, List<Dependency> dependencies) {}

    static Manifest parse(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        factory.setNamespaceAware(true);
        Element root = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml))).getDocumentElement();
        Element metadata = needed(root, "metadata");
        String id = needed(metadata, "id").getTextContent().strip();
        Options.validateId("package", id, false);
        Version version = Version.parse(needed(metadata, "version").getTextContent());
        Element container = children(metadata, "dependencies").stream().findFirst().orElse(null);
        return new Manifest(id, version, container == null ? List.of() : selectDependencies(container));
    }

    private static List<Dependency> selectDependencies(Element container) {
        List<Element> selected = children(container, "dependency");
        List<Element> groups = children(container, "group");
        int best = NOT_FOUND; // Заменили -1 на константу

        for (Element group : groups) {
            int score = compatibilityScore(group.getAttribute("targetFramework"));
            if (score > best) {
                selected = children(group, "dependency");
                best = score;
            }
        }
        // Заменили < 0 на < MIN_SCORE
        if (best < MIN_SCORE && !groups.isEmpty() && selected.isEmpty()) {
            throw new IllegalArgumentException("В nuspec отсутствует группа зависимостей для .NET 8");
        }
        return selected.stream().map(Nuspec::dependency).toList();
    }

    private static Dependency dependency(Element element) {
        String id = element.getAttribute("id");
        Options.validateId("package", id, false);
        return new Dependency(id, element.getAttribute("version"));
    }

    private static int compatibilityScore(String input) {
        String normalized = input.strip().toLowerCase(Locale.ROOT)
                .replace(",version=v", "").replaceFirst("^\\.", "");
        if (normalized.isEmpty()) {
            return FOUND; // Заменили 0 на константу
        }
        var match = FRAMEWORK.matcher(normalized);
        if (!match.matches()) {
            return NOT_FOUND; // Заменили -1 на константу
        }
        int version = Integer.parseInt(match.group(2)) * 100 + Integer.parseInt(match.group(3));
        return switch (match.group(1)) {
            case "net" -> version >= NET_5 && version <= NET_8 ? 3_000 + version : NOT_FOUND;
            case "netcoreapp" -> coreScore(version);
            case "netstandard" -> version <= STANDARD_2_1 ? 1_000 + version : NOT_FOUND;
            default -> NOT_FOUND; // Заменили -1 на константу
        };
    }

    private static int coreScore(int version) {
        if (version >= NET_5) {
            return version <= NET_8 ? 3_000 + version : NOT_FOUND;
        }
        return version <= CORE_3_1 ? 2_000 + version : NOT_FOUND;
    }

    private static Element needed(Element parent, String name) {
        return children(parent, name).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("В nuspec отсутствует " + name));
    }

    private static List<Element> children(Element parent, String name) {
        List<Element> children = new ArrayList<>();
        for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element element && name.equals(element.getLocalName())) {
                children.add(element);
            }
        }
        return children;
    }
}