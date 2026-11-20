import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackageGraphTest {
    @Test
    void validatesCommandLineOptions() {
        SelfTest.testCli();
    }

    @Test
    void traversesGraphsAndHandlesCycles() throws Exception {
        SelfTest.testGraph();
    }

    @Test
    void resolvesNuGetVersionRanges() {
        SelfTest.testVersionRanges();
    }

    @Test
    void readsLocalNuGetFeedAndExportsThreeGraphs(@TempDir Path directory) throws Exception {
        SelfTest.testNuget(directory);
    }
}
