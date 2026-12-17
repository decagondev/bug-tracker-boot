package com.legacytonew.bugzooky.web.api;

import java.util.List;

/** Whether the signed-in person watches a bug, and everyone who does, by id (W22.S1). */
public record WatchDto(boolean watching, List<PersonDto> watchers) {
}
