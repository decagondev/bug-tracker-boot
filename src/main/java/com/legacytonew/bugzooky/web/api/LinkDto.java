package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.LinkService;
import com.legacytonew.bugzooky.bugs.domain.Bug;

/** A link as a bug sees it (W21.S4): its kind from that side, and the other bug, briefly. */
public record LinkDto(int id, String kind, LinkedBugDto bug) {

    /** The other bug a link names: enough to show and open it. */
    public record LinkedBugDto(int id, String shortDescription, String status) {
    }

    static LinkDto of(LinkService.Seen seen, Bug other) {
        return new LinkDto(seen.id(), seen.kind().name(), new LinkedBugDto(other.getId(), other.getShortDescription(),
                BugDto.name(other.getStatus())));
    }
}
