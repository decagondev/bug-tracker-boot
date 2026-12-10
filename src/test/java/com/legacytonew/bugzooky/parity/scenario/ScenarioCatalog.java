package com.legacytonew.bugzooky.parity.scenario;

import java.util.List;

/** A group of scenarios, usually one feature area (identity, bugs, attachments...). */
public interface ScenarioCatalog {

    List<Scenario<?>> scenarios();
}
