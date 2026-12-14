package com.legacytonew.bugzooky.parity.driver;

import java.util.Map;

/**
 * Requests only a client of the API can make, which no screen sends (W9.S3): a body with properties the
 * screens don't have, and a write without the CSRF header. They carry what the pages' crafted posts proved
 * (BHV-047, BHV-052, BHV-055) over to the API, the surface that stays when the pages are gone.
 */
public interface ApiDetailsDriver extends ParityDriver {

    /** Changes a bug as the app does, with these properties added to the body, or put in place of the form's. */
    Outcome changeBugWithExtraProperties(BugForm form, Map<String, Object> extra);

    /** Sends the same change without the CSRF header; the HTTP status that came back. */
    int changeBugWithoutTheToken(BugForm form);
}
