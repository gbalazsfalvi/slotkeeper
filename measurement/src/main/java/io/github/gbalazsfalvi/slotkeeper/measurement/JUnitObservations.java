package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;

/** Reads only testcase identity/status/time; system output and exception payloads are excluded. */
final class JUnitObservations {
  private final List<Entry> entries = new ArrayList<>();

  JUnitObservations(Path root, Instant started) throws Exception {
    var factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
    factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    factory.setXIncludeAware(false);
    factory.setExpandEntityReferences(false);
    var parser = factory.newDocumentBuilder();
    for (String module : List.of("core", "application", "admission-protocol", "issuer"))
      for (String scope : List.of("test", "integrationTest")) {
        Path directory = root.resolve(module + "/build/test-results/" + scope);
        if (!Files.isDirectory(directory)) continue;
        try (var files = Files.list(directory)) {
          for (Path file :
              files
                  .filter(
                      path ->
                          path.getFileName().toString().startsWith("TEST-")
                              && path.toString().endsWith(".xml"))
                  .toList()) {
            if (Files.getLastModifiedTime(file).toInstant().isBefore(started)) continue;
            if (Files.size(file) > 16_777_216)
              throw new IOException("A test result exceeded its bounded inspection size.");
            Document document = parser.parse(file.toFile());
            NodeList tests = document.getElementsByTagName("testcase");
            for (int i = 0; i < tests.getLength(); i++) {
              Element test = (Element) tests.item(i);
              Outcome outcome =
                  test.getElementsByTagName("failure").getLength() > 0
                      ? Outcome.FAIL
                      : test.getElementsByTagName("error").getLength() > 0
                          ? Outcome.ERROR
                          : test.getElementsByTagName("skipped").getLength() > 0
                              ? Outcome.INCOMPLETE
                              : Outcome.PASS;
              double seconds = Double.parseDouble(test.getAttribute("time"));
              if (!Double.isFinite(seconds) || seconds < 0)
                throw new IOException("Invalid test duration.");
              entries.add(
                  new Entry(
                      module,
                      scope,
                      test.getAttribute("classname"),
                      test.getAttribute("name"),
                      outcome,
                      Math.round(seconds * 1000)));
            }
          }
        }
      }
  }

  CaseObservation observe(SecurityCase scenario, Selector... selectors) {
    int count = 0;
    long duration = 0;
    Outcome outcome = Outcome.PASS;
    for (Selector selector : selectors) {
      var selected =
          entries.stream()
              .filter(
                  entry ->
                      entry.module.equals(selector.module)
                          && entry.scope.equals(selector.scope)
                          && entry.className.endsWith("." + selector.className)
                          && entry.name.startsWith(selector.prefix))
              .toList();
      if (selected.size() < selector.minimum) outcome = combine(outcome, Outcome.INCOMPLETE);
      for (var entry : selected) {
        count++;
        duration += entry.duration;
        outcome = combine(outcome, entry.outcome);
      }
    }
    return new CaseObservation(
        scenario,
        outcome,
        Map.of(Observation.TESTS, (long) count, Observation.DURATION_MILLIS, duration));
  }

  private static Outcome combine(Outcome one, Outcome other) {
    for (Outcome state : List.of(Outcome.FAIL, Outcome.ERROR, Outcome.INCOMPLETE))
      if (one == state || other == state) return state;
    return Outcome.PASS;
  }

  record Selector(String module, String scope, String className, String prefix, int minimum) {}

  private record Entry(
      String module, String scope, String className, String name, Outcome outcome, long duration) {}
}
