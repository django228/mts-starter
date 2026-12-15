import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.regex.*;
import javax.xml.parsers.*;
import org.w3c.dom.*;

class RunChecks {
    static final Set<String> REQUIRED = Set.of(
            "UT01", "UT02", "UT03", "API01", "API02",
            "API03", "DB01", "DB02", "UI01", "UI02"
    );
    static final Pattern ID = Pattern.compile("^(UT0[1-3]|API0[1-3]|DB0[12]|UI0[12])_");
    static Path artifact;

    public static void main(String[] args) throws Exception {
        String mode = args.length == 0 ? "full" : args[0];
        if (!Set.of("preflight", "full", "smoke", "failure").contains(mode)) {
            throw new IllegalArgumentException("Режим: preflight | full | smoke | failure");
        }

        artifact = Path.of("artifacts", mode + "_" + Instant.now().toEpochMilli());
        Files.createDirectories(artifact);
        System.out.println("Режим " + mode + ". Логи: " + artifact.toAbsolutePath());

        List<String> test = new ArrayList<>(List.of("clean", "test"));
        if (mode.equals("preflight")) test.add("-Ppreflight");
        if (mode.equals("smoke")) test.add("-Psmoke");
        if (mode.equals("failure")) test.add("-Ddemo.fail=true");

        long start = System.nanoTime();
        int maven = run(test, "maven.log");
        double seconds = (System.nanoTime() - start) / 1e9;

        int tests = 0;
        int skipped = 0;
        int failed = 0;
        Set<String> ids = new TreeSet<>();

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

        Path reports = Path.of("target/surefire-reports");
        if (Files.isDirectory(reports)) {
            try (var reportFiles = Files.list(reports)) {
                for (Path file : reportFiles
                        .filter(path -> path.getFileName().toString().startsWith("TEST-")
                                && path.toString().endsWith(".xml"))
                        .toList()) {
                    NodeList cases = factory.newDocumentBuilder()
                            .parse(file.toFile())
                            .getElementsByTagName("testcase");

                    for (int i = 0; i < cases.getLength(); i++) {
                        Element testCase = (Element) cases.item(i);
                        tests++;
                        if (testCase.getElementsByTagName("skipped").getLength() > 0) skipped++;
                        if (testCase.getElementsByTagName("failure").getLength()
                                + testCase.getElementsByTagName("error").getLength() > 0) failed++;

                        Matcher match = ID.matcher(testCase.getAttribute("name"));
                        if (match.find()) ids.add(match.group(1));
                    }
                }
            }
        }

        Set<String> missing = new TreeSet<>(REQUIRED);
        missing.removeAll(ids);

        boolean gate = tests > 0 && skipped == 0 && failed == 0;
        if (mode.equals("full") || mode.equals("failure")) gate = gate && missing.isEmpty();
        if (mode.equals("smoke")) gate = gate && ids.size() == 3;

        int allure = run(List.of("allure:report"), "allure.log");
        for (String path : List.of("surefire-reports", "allure-results", "site/allure-maven-plugin")) {
            copy(Path.of("target", path), artifact.resolve(path));
        }

        int exit = maven != 0 ? maven : !gate ? 6 : allure != 0 ? allure : 0;
        String summary = "mode=" + mode + "\n"
                + "exit=" + exit + "\n"
                + "maven_exit=" + maven + "\n"
                + "allure_exit=" + allure + "\n"
                + "tests=" + tests + "\n"
                + "passed=" + (tests - skipped - failed) + "\n"
                + "skipped=" + skipped + "\n"
                + "failed=" + failed + "\n"
                + "seconds=" + String.format(Locale.ROOT, "%.3f", seconds) + "\n"
                + "scenario_ids=" + String.join(",", ids) + "\n"
                + "missing_ids=" + String.join(",", missing) + "\n";

        Files.writeString(artifact.resolve("summary.properties"), summary);
        System.out.println(summary);

        if (mode.equals("preflight")) {
            System.out.println("Preflight проверяет только среду. Он не означает, что итоговая работа выполнена.");
        }
        if (exit != 0) System.err.println("Проверка не пройдена. Смотрите сохранённые логи.");
        System.exit(exit);
    }

    static int run(List<String> args, String log) throws Exception {
        List<String> command = new ArrayList<>();
        if (System.getProperty("os.name").startsWith("Windows")) {
            command.addAll(List.of("cmd", "/c", "mvn.cmd"));
        } else {
            command.add("mvn");
        }

        command.addAll(List.of("-B", "-ntp"));
        String repo = System.getenv("WORKSHOP_MAVEN_REPO");
        if (repo != null && !repo.isBlank()) command.add("-Dmaven.repo.local=" + repo);
        command.addAll(args);

        Process process = new ProcessBuilder(command)
                .redirectErrorStream(true)
                .redirectOutput(artifact.resolve(log).toFile())
                .start();

        if (!process.waitFor(15, java.util.concurrent.TimeUnit.MINUTES)) {
            process.destroyForcibly();
            process.waitFor();
            return 124;
        }
        return process.exitValue();
    }

    static void copy(Path from, Path to) throws Exception {
        if (!Files.exists(from)) return;

        try (var paths = Files.walk(from)) {
            for (Path path : paths.toList()) {
                Path destination = to.resolve(from.relativize(path));
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else {
                    Files.createDirectories(destination.getParent());
                    Files.copy(path, destination, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
    }
}
