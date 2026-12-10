package com.legacytonew.bugzooky.guardrails;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * GR-08: a suppressed vulnerability must say why (naming the RISK or ENV entry that tracks it) and
 * until when; an expired suppression is a failure here before it is one in the dependency check.
 */
class DependencySuppressionsTest {

    static final Path FILE = Path.of("quality", "dependency-check-suppressions.xml");

    @Test
    void everySuppressionHasAReasonAndAFutureExpiry() throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        NodeList suppressions = factory.newDocumentBuilder().parse(FILE.toFile()).getElementsByTagNameNS("*", "suppress");
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < suppressions.getLength(); i++) {
            Element s = (Element) suppressions.item(i);
            NodeList notes = s.getElementsByTagNameNS("*", "notes");
            String reason = notes.getLength() == 0 ? "" : notes.item(0).getTextContent().strip();
            if (!reason.matches("(?s).*\\b(RISK|ENV)-\\d{3}\\b.*")) {
                problems.add("suppression " + (i + 1) + " gives no reason naming a RISK or ENV entry");
            }
            String until = s.getAttribute("until");
            if (until.isEmpty()) {
                problems.add("suppression " + (i + 1) + " has no until=\"YYYY-MM-DDZ\" expiry");
            } else if (!LocalDate.parse(until.replace("Z", "")).isAfter(LocalDate.now())) {
                problems.add("suppression " + (i + 1) + " expired on " + until + ": fix the dependency or renew it with a reason");
            }
        }
        assertThat(problems).isEmpty();
    }
}
