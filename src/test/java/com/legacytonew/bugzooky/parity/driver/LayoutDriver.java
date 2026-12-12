package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/** The shared layout around every screen (BHV-044) and the files it links (BHV-056). */
public interface LayoutDriver extends ParityDriver {

    /** The navigation links a screen offers, in order, by their visible text. */
    List<String> navigation(Screen screen);

    /** One of the layout's own files under {@code /examples/bugzooky/}, such as {@code bugzooky.css}, as served. */
    Download staticFile(String name);
}
