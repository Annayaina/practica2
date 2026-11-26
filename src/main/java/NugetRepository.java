import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

final class NugetRepository {
    private static final String STRING = "\"(?:[^\"\\\\]|\\\\.)*\"";
    private static final Pattern OBJECT = Pattern.compile("\\{(?:" + STRING + "|[^\"{}])*}");
    private static final Pattern QUOTED = Pattern.compile(STRING);
    private static final Pattern VERSIONS = Pattern.compile("\"versions\"\\s*:\\s*\\[((?:" + STRING + "|[\\s,])*)]");
    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final int HTTP_OK = 200;
    private static final int VERSIONS_ARE_EQUAL = 0;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private final URI base;
    private final Map<String, List<Version>> available = new HashMap<>();
    private final Map<String, Nuspec.Manifest> manifests = new HashMap<>();

    NugetRepository(String serviceIndex) throws IOException, InterruptedException {
        base = packageBase(get(URI.create(serviceIndex)));
    }

    private static URI packageBase(String json) {
        var objects = OBJECT.matcher(json);
        while (objects.find()) {
            String object = objects.group();
            String type = field(object, "@type");
            if (type.startsWith("PackageBaseAddress/")) {
                String url = field(object, "@id");
                URI uri = URI.create(url.endsWith("/") ? url : url + "/");
                if (uri.getHost() != null && List.of("https", "http").contains(uri.getScheme())) {
                    return uri;
                }
            }
        }
        throw new IllegalArgumentException("Индекс NuGet V3 не содержит PackageBaseAddress");
    }

    private static String field(String object, String name) {
        var field = Pattern.compile("\"" + name + "\"\\s*:\\s*(" + STRING + ")").matcher(object);
        return field.find() ? unquote(field.group(1)) : "";
    }

    private static String unquote(String value) {
        return value.substring(1, value.length() - 1).replace("\\/", "/");
    }

    private String get(URI uri) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(uri).timeout(TIMEOUT).GET().build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != HTTP_OK) {
            throw new IOException("HTTP " + response.statusCode() + " при загрузке " + uri);
        }
        return response.body();
    }

    List<Version> versions(String name) throws IOException, InterruptedException {
        String id = name.toLowerCase(Locale.ROOT);
        if (!available.containsKey(id)) {
            var list = VERSIONS.matcher(get(base.resolve(id + "/index.json")));
            if (!list.find()) {
                throw new IOException("Сервер не вернул список версий для " + name);
            }
            List<Version> versions = QUOTED.matcher(list.group(1)).results()
                    .map(match -> Version.parse(unquote(match.group()))).toList();
            available.put(id, versions);
        }
        return available.get(id);
    }

    Version rootVersion(String id, String explicit) throws IOException, InterruptedException {
        List<Version> versions = versions(id);
        if (!explicit.isEmpty()) {
            return VersionRange.parse("[" + explicit + "]").select(versions, id + " " + explicit);
        }
        return VersionRange.parse("*").select(versions, id + " (стабильная версия)");
    }

    Nuspec.Manifest manifest(String name, Version version) throws Exception {
        String id = name.toLowerCase(Locale.ROOT);
        String folder = version.text().toLowerCase(Locale.ROOT);
        String key = id + "/" + folder;
        if (!manifests.containsKey(key)) {
            Nuspec.Manifest manifest = Nuspec.parse(get(base.resolve(key + "/" + id + ".nuspec")));
            if (!manifest.id().equalsIgnoreCase(name) || manifest.version().compareTo(version) != VERSIONS_ARE_EQUAL) {
                throw new IOException("Сервер вернул манифест другого пакета: " + key);
            }
            manifests.put(key, manifest);
        }
        return manifests.get(key);
    }
}
