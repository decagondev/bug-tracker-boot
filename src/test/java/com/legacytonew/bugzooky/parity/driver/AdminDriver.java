package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/** The administration page: people and components. */
public interface AdminDriver extends ParityDriver {

    List<PersonRow> people();

    List<String> components();
}
