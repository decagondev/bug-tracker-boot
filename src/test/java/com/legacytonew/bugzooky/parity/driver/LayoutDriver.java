package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/** The shared layout around every screen (BHV-044). */
public interface LayoutDriver extends ParityDriver {

    /** The navigation links a screen offers, in order, by their visible text. */
    List<String> navigation(Screen screen);
}
