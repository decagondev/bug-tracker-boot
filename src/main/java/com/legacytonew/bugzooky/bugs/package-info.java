/**
 * Bugs: Bug, Attachment, Status, Priority; BugService and the BugRepository port (W2.S2 to W2.S5).
 *
 * <p>Layout (PRD 4.1, rules in {@code ModuleRulesTest}): {@code domain} holds the entities and values;
 * {@code application} the service interfaces and their implementations, which other modules and the
 * web layers may call; {@code application.port} the repository ports and {@code adapter} their
 * implementations, both private to this module. Domain and application code is plain Java: no
 * Stripes, no servlet API, no web classes.
 */
package com.legacytonew.bugzooky.bugs;
