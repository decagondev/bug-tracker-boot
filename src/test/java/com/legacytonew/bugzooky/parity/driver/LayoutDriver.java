package com.legacytonew.bugzooky.parity.driver;

import java.util.List;

/** The shared layout around every screen (BHV-044) and the files it links (BHV-056). */
public interface LayoutDriver extends ParityDriver {

    /** The navigation links a screen offers, in order, by their visible text. */
    List<String> navigation(Screen screen);

    /** The title a screen shows above its content, as a person reads it: "Bug List", or "Sign in" (DEV-044). */
    String title(Screen screen);

    /** One of the layout's own files under {@code /examples/bugzooky/}, such as {@code bugzooky.css}, as served. */
    Download staticFile(String name);
}
