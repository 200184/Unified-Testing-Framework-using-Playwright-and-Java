package com.framework.core.report;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Builds one self-contained HTML report from the Surefire XML of every module.
 * Shows totals (passed, failed, skipped), per-module counts, failure details and a filterable test table.
 *
 * Usage: ReportGenerator <projectRoot> <outputDir> [orchestratorSummaryFile]
 */
public final class ReportGenerator {

    public enum Status { PASSED, FAILED, ERROR, SKIPPED }

    public record Result(String module, String suite, String name, Status status, double seconds, String message) {
    }

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private ReportGenerator() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 2) {
            System.err.println("Usage: ReportGenerator <projectRoot> <outputDir> [summaryFile]");
            System.exit(2);
        }
        Path root = Paths.get(args[0]).toAbsolutePath().normalize();
        Path out = Paths.get(args[1]).toAbsolutePath().normalize();
        Path summary = args.length > 2 ? Paths.get(args[2]) : null;

        List<Result> results = collect(root);
        Files.createDirectories(out);
        Files.writeString(out.resolve("index.html"), render(results, summary));
        long failed = results.stream().filter(r -> r.status() == Status.FAILED || r.status() == Status.ERROR).count();
        System.out.printf("Report: %s  (%d tests, %d failed)%n", out.resolve("index.html"), results.size(), failed);
    }

    /** Reads every TEST-*.xml under a target/surefire-reports folder below root. */
    static List<Result> collect(Path root) throws IOException {
        List<Path> files;
        try (Stream<Path> walk = Files.walk(root, 5)) {
            files = walk.filter(p -> {
                String name = p.getFileName().toString();
                return name.startsWith("TEST-") && name.endsWith(".xml")
                        && p.toString().contains("surefire-reports");
            }).sorted().toList();
        }
        List<Result> results = new ArrayList<>();
        for (Path file : files) {
            String module = root.relativize(file).getName(0).toString();
            results.addAll(parse(file, module));
        }
        return results;
    }

    static List<Result> parse(Path file, String module) throws IOException {
        List<Result> results = new ArrayList<>();
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            var document = factory.newDocumentBuilder().parse(file.toFile());
            NodeList cases = document.getElementsByTagName("testcase");
            for (int i = 0; i < cases.getLength(); i++) {
                Element tc = (Element) cases.item(i);
                Status status = Status.PASSED;
                String message = "";
                for (Element child : children(tc)) {
                    switch (child.getTagName()) {
                        case "failure" -> { status = Status.FAILED; message = firstLine(child); }
                        case "error" -> { status = Status.ERROR; message = firstLine(child); }
                        case "skipped" -> status = Status.SKIPPED;
                        default -> { }
                    }
                }
                double seconds = parseSeconds(tc.getAttribute("time"));
                results.add(new Result(module, simpleName(tc.getAttribute("classname")), tc.getAttribute("name"),
                        status, seconds, message));
            }
        } catch (Exception e) {
            throw new IOException("Cannot read " + file + ": " + e.getMessage(), e);
        }
        return results;
    }

    static String render(List<Result> results, Path summary) throws IOException {
        long total = results.size();
        long passed = count(results, Status.PASSED);
        long failed = count(results, Status.FAILED) + count(results, Status.ERROR);
        long skipped = count(results, Status.SKIPPED);
        double seconds = results.stream().mapToDouble(Result::seconds).sum();
        double passRate = total == 0 ? 0 : passed * 100.0 / total;
        String verdict = failed == 0 && total > 0 ? "PASSED" : (total == 0 ? "NO TESTS" : "FAILED");
        String verdictClass = failed == 0 && total > 0 ? "ok" : "bad";

        StringBuilder html = new StringBuilder();
        html.append("""
                <!doctype html><html lang="en"><head><meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Test Report</title>
                <style>
                :root { --bg:#f6f8fa; --fg:#1f2328; --card:#fff; --line:#d0d7de; --ok:#1a7f37; --bad:#cf222e; --skip:#9a6700; }
                @media (prefers-color-scheme: dark) { :root { --bg:#0d1117; --fg:#e6edf3; --card:#161b22; --line:#30363d; } }
                body { margin:0; font:14px/1.5 system-ui,sans-serif; background:var(--bg); color:var(--fg); }
                main { max-width:1100px; margin:0 auto; padding:24px 16px; }
                h1 { margin:0 0 4px; font-size:24px; } .muted { color:#8c959f; }
                .cards { display:grid; grid-template-columns:repeat(auto-fit,minmax(150px,1fr)); gap:12px; margin:20px 0; }
                .card { background:var(--card); border:1px solid var(--line); border-radius:8px; padding:14px; }
                .card b { display:block; font-size:26px; } .card span { color:#8c959f; font-size:12px; text-transform:uppercase; }
                .ok { color:var(--ok); } .bad { color:var(--bad); } .skip { color:var(--skip); }
                table { width:100%; border-collapse:collapse; background:var(--card); border:1px solid var(--line); border-radius:8px; overflow:hidden; }
                th, td { text-align:left; padding:8px 10px; border-bottom:1px solid var(--line); vertical-align:top; }
                th { background:rgba(127,127,127,.12); font-size:12px; text-transform:uppercase; }
                .badge { padding:2px 8px; border-radius:10px; font-size:12px; font-weight:600; color:#fff; }
                .b-PASSED { background:var(--ok); } .b-FAILED,.b-ERROR { background:var(--bad); } .b-SKIPPED { background:var(--skip); }
                section { margin-top:28px; } h2 { font-size:18px; margin:0 0 10px; }
                input { width:100%; box-sizing:border-box; padding:8px; border:1px solid var(--line); border-radius:6px; background:var(--card); color:var(--fg); margin-bottom:10px; }
                pre { white-space:pre-wrap; word-break:break-word; margin:0; font-size:12px; }
                @media (max-width:640px) { th:nth-child(3), td:nth-child(3) { display:none; } }
                </style></head><body><main>
                """);
        html.append("<h1>Test Report <span class=\"%s\">%s</span></h1>".formatted(verdictClass, verdict));
        html.append("<div class=\"muted\">Generated ").append(LocalDateTime.now().format(STAMP))
                .append(" &middot; ").append(String.format("%.1f s of test time", seconds)).append("</div>");

        html.append("<div class=\"cards\">");
        card(html, "Total", String.valueOf(total), "");
        card(html, "Passed", String.valueOf(passed), "ok");
        card(html, "Failed", String.valueOf(failed), failed > 0 ? "bad" : "");
        card(html, "Skipped", String.valueOf(skipped), skipped > 0 ? "skip" : "");
        card(html, "Pass rate", String.format("%.1f%%", passRate), "");
        html.append("</div>");

        html.append("<section><h2>By module</h2><table><tr><th>Module</th><th>Total</th><th>Passed</th>"
                + "<th>Failed</th><th>Skipped</th></tr>");
        for (Map.Entry<String, List<Result>> e : groupByModule(results).entrySet()) {
            List<Result> rs = e.getValue();
            html.append("<tr><td>").append(esc(e.getKey())).append("</td><td>").append(rs.size())
                    .append("</td><td class=\"ok\">").append(count(rs, Status.PASSED))
                    .append("</td><td class=\"bad\">").append(count(rs, Status.FAILED) + count(rs, Status.ERROR))
                    .append("</td><td class=\"skip\">").append(count(rs, Status.SKIPPED)).append("</td></tr>");
        }
        html.append("</table></section>");

        List<Result> failures = results.stream()
                .filter(r -> r.status() == Status.FAILED || r.status() == Status.ERROR).toList();
        if (!failures.isEmpty()) {
            html.append("<section><h2>Failures (").append(failures.size()).append(")</h2><table>"
                    + "<tr><th>Test</th><th>Class</th><th>Message</th></tr>");
            for (Result r : failures) {
                html.append("<tr><td>").append(esc(r.name())).append("</td><td>").append(esc(r.suite()))
                        .append("</td><td><pre>").append(esc(r.message())).append("</pre></td></tr>");
            }
            html.append("</table></section>");
        }

        html.append("<section><h2>All tests</h2><input id=\"filter\" placeholder=\"Filter by name, class or status\">"
                + "<table id=\"tests\"><tr><th>Status</th><th>Test</th><th>Class</th><th>Module</th>"
                + "<th>Time (s)</th></tr>");
        for (Result r : results) {
            html.append("<tr><td><span class=\"badge b-").append(r.status()).append("\">").append(r.status())
                    .append("</span></td><td>").append(esc(r.name())).append("</td><td>").append(esc(r.suite()))
                    .append("</td><td>").append(esc(r.module())).append("</td><td>")
                    .append(String.format("%.3f", r.seconds())).append("</td></tr>");
        }
        html.append("</table></section>");

        if (summary != null && Files.exists(summary)) {
            html.append("<section><h2>Suite run summary</h2><pre>")
                    .append(esc(Files.readString(summary))).append("</pre></section>");
        }

        html.append("""
                <script>
                document.getElementById('filter').addEventListener('input', function (e) {
                  var q = e.target.value.toLowerCase();
                  document.querySelectorAll('#tests tr').forEach(function (row, i) {
                    if (i === 0) return;
                    row.style.display = row.textContent.toLowerCase().indexOf(q) > -1 ? '' : 'none';
                  });
                });
                </script>
                </main></body></html>
                """);
        return html.toString();
    }

    private static void card(StringBuilder html, String label, String value, String cls) {
        html.append("<div class=\"card\"><span>").append(label).append("</span><b class=\"").append(cls)
                .append("\">").append(value).append("</b></div>");
    }

    private static Map<String, List<Result>> groupByModule(List<Result> results) {
        Map<String, List<Result>> grouped = new LinkedHashMap<>();
        results.stream().sorted(Comparator.comparing(Result::module))
                .forEach(r -> grouped.computeIfAbsent(r.module(), k -> new ArrayList<>()).add(r));
        return grouped;
    }

    private static long count(List<Result> results, Status status) {
        return results.stream().filter(r -> r.status() == status).count();
    }

    private static List<Element> children(Element parent) {
        List<Element> out = new ArrayList<>();
        NodeList nodes = parent.getChildNodes();
        for (int i = 0; i < nodes.getLength(); i++) {
            Node n = nodes.item(i);
            if (n instanceof Element el) {
                out.add(el);
            }
        }
        return out;
    }

    private static String firstLine(Element el) {
        String text = el.getAttribute("message");
        if (text.isBlank()) {
            text = el.getTextContent();
        }
        return text == null ? "" : text.lines().findFirst().orElse("").trim();
    }

    private static double parseSeconds(String value) {
        try {
            return Double.parseDouble(value.replace(',', '.'));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String simpleName(String className) {
        int dot = className.lastIndexOf('.');
        return dot < 0 ? className : className.substring(dot + 1);
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
