package com.legacytonew.bugzooky.parity.driver;

import java.util.List;
import java.util.Map;

/** The shared layout around every screen (BHV-044) and the files it links (BHV-056). */
public interface LayoutDriver extends ParityDriver {

    /** The navigation links a screen offers, in order, by their visible text. */
    List<String> navigation(Screen screen);

    /** The title a screen shows above its content, as a person reads it: "Bug List", or "Sign in" (DEV-044). */
    String title(Screen screen);

    /**
     * The bug list as a board (DEV-045): each column's name, in order, with the ids of the bugs in it, in order.
     * The pages have no board.
     */
    Map<String, List<Integer>> board();

    /**
     * The bug list after "Assigned to me" (DEV-047, W18.S1): the ids it shows, in order, and whether the toggle
     * says it is pressed. The pages have no such toggle.
     */
    Mine assignedToMe();

    /** What "Assigned to me" shows: the bugs' ids, and whether the toggle is pressed. */
    record Mine(List<Integer> ids, boolean pressed) {}

    /** One of the layout's own files under {@code /examples/bugzooky/}, such as {@code bugzooky.css}, as served. */
    Download staticFile(String name);
}
