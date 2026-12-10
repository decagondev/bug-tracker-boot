# Parity scorecards

The parity scorecard as it stood at each wave gate (GR-16), newest first. `ParityTest` writes the
current one to `target/parity/scorecard.md` on every build; at a wave gate it is copied here.

## Wave 2 gate — 2026-12-10

At commit `9f26b31` (W2.S7) plus the gate's own changes. Still one driver, HTML. 48 of 52 behaviours
pass. BHV-046 (data lost on restart) is covered only in the differential run, which can restart the
app; BHV-018, BHV-047 and BHV-052 aren't applicable to HTML (BHV-052 needs a crafted request). The
differential run against `baseline/wave-0` (`ParityDifferentialTest`, 20 minutes 38 seconds): 78 of 90
scenarios match, 4 differ by design (DEV-001), and 8 are listed baseline gaps (BUG-021: 5,
RISK-005: 3), the same as at the Wave 1 gate. The new BHV-051 scenario and BHV-046 were then run
against the baseline on their own and both match.

Generated 2026-12-10T20:35:28Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 48 | 0 | 0 | 1 | 3 | 90 / 91 |

- **html**: legacy HTML forms over HTTP at the app the build starts (embedded)

52 behaviours, 91 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 3 |
| BHV-002 | Login | Preserve | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 1 |
| BHV-005 | Login | DEV-001 | ✅ | 1 |
| BHV-006 | Login | Preserve (validation added by DEV-004) | ✅ | 2 |
| BHV-007 | Layout | Preserve | ✅ | 1 |
| BHV-008 | Logout | Preserve | ✅ | 1 |
| BHV-009 | Register | Preserve | ✅ | 2 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 2 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change) | ✅ | 1 |
| BHV-014 | Login | DEV-009 | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | 1 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve | ✅ | 1 |
| BHV-018 | List | Preserve | ➖ | 0 |
| BHV-019 | List | Preserve | ✅ | 1 |
| BHV-020 | Form | Preserve (DEV-014 proposed) | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 1 |
| BHV-023 | Validate | Preserve | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | 10 |
| BHV-025 | Validate | Preserve | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | 1 |
| BHV-027 | Save | Preserve (DEV-008 under review) | ✅ | 2 |
| BHV-028 | Save | Preserve | ✅ | 2 |
| BHV-029 | Save | Preserve (DEV-013 proposed) | ✅ | 2 |
| BHV-030 | Download | Preserve | ✅ | 6 |
| BHV-031 | Download | DEV-002 | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | 1 |
| BHV-051 | Converters | Preserve until DEV-016 | ✅ | 1 |
| BHV-052 | Converters | Preserve | ➖ | 0 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | 2 |
| BHV-034 | Bulk | Preserve | ✅ | 2 |
| BHV-035 | Bulk | Preserve | ✅ | 1 |
| BHV-036 | Bulk | Preserve | ✅ | 2 |
| BHV-037 | Admin | Preserve | ✅ | 1 |
| BHV-038 | Admin | Preserve | ✅ | 4 |
| BHV-039 | Admin | Preserve (DEV-009 adds password on create) | ✅ | 3 |
| BHV-040 | Admin | Preserve (*decide in W5.S2*; DEV-015 proposed) | ✅ | 3 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | 1 |
| BHV-042 | Admin | Preserve | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus BUG-005 link) | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003) | ✅ | 5 |
| BHV-046 | Data | DEV-006 | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ➖ | 0 |
| BHV-048 | URLs | Preserve until DEV-011 | ✅ | 2 |
| BHV-049 | Locale | Preserve | ✅ | 4 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅

### Known legacy defects asserted as-is

- BUG-009: BHV-014 A person added on the admin page can't log in: server error [html] ✅
- BUG-022: BHV-020 The add form defaults priority to Medium and selects no status [html] ✅
- BUG-022: BHV-020 A bug saved from the add form as it comes has no status [html] ✅
- BUG-027: BHV-051 A typed bug id that isn't a number is an error naming the field, not the value [html] ✅
- BUG-023: BHV-029 A rejected save still changes the bug [html] ✅
- BUG-017: BHV-050 A non-Latin-1 file name round-trips, but the download carries no name [html] ✅
- BUG-024: BHV-040 Saving a bug whose component was deleted moves it to the first component [html] ✅

## Wave 1 gate — 2026-12-10

At commit `d6612a6` (W1.S14). The HTML driver is the only driver so far. 47 of 50 behaviours pass;
BHV-046 (data lost on restart) isn't covered in the embedded build, because only the differential
run can restart the app; BHV-018 and BHV-047 aren't applicable to HTML. The differential run against
`baseline/wave-0` the same day: 78 of 90 scenarios match, and the 12 that differ are DEV-001 (4) and
known baseline gaps (BUG-021: 5, RISK-005: 3).

Generated 2026-12-10T14:41:55Z from `docs/parity-matrix.md` and the scenario catalogue.

✅ pass · ❌ fail · ⚖️ approved deviation (not scored) · ⬜ not covered · ➖ not applicable

### Summary

| Driver | Parity score | ✅ | ❌ | ⚖️ | ⬜ | ➖ | Scenarios run |
|---|---|---|---|---|---|---|---|
| html | 100.0 % | 47 | 0 | 0 | 1 | 2 | 89 / 90 |

- **html**: legacy HTML forms over HTTP at the app the build starts (embedded)

50 behaviours, 90 scenarios run.

### Behaviours

| Behaviour | Area | Policy | html | Scenarios |
|---|---|---|---|---|
| BHV-001 | Auth | Preserve | ✅ | 3 |
| BHV-002 | Login | Preserve | ✅ | 1 |
| BHV-003 | Login | DEV-001 | ✅ | 2 |
| BHV-004 | Login | DEV-001 | ✅ | 1 |
| BHV-005 | Login | DEV-001 | ✅ | 1 |
| BHV-006 | Login | Preserve (validation added by DEV-004) | ✅ | 2 |
| BHV-007 | Layout | Preserve | ✅ | 1 |
| BHV-008 | Logout | Preserve | ✅ | 1 |
| BHV-009 | Register | Preserve | ✅ | 2 |
| BHV-010 | Register | Preserve | ✅ | 1 |
| BHV-011 | Register | Preserve | ✅ | 2 |
| BHV-012 | Register | Preserve | ✅ | 2 |
| BHV-013 | Register | Preserve outcome (mechanism may change) | ✅ | 1 |
| BHV-014 | Login | DEV-009 | ✅ | 1 |
| BHV-015 | Robustness | DEV-010 | ✅ | 1 |
| BHV-016 | Seed | Preserve (dev/test seed) | ✅ | 1 |
| BHV-017 | List | Preserve | ✅ | 1 |
| BHV-018 | List | Preserve | ➖ | 0 |
| BHV-019 | List | Preserve | ✅ | 1 |
| BHV-020 | Form | Preserve (DEV-014 proposed) | ✅ | 3 |
| BHV-021 | Form | Preserve | ✅ | 2 |
| BHV-022 | Form | Preserve in UI; DEV-007 in API | ✅ | 1 |
| BHV-023 | Validate | Preserve | ✅ | 1 |
| BHV-024 | Validate | Preserve | ✅ | 10 |
| BHV-025 | Validate | Preserve | ✅ | 4 |
| BHV-026 | Save | Preserve | ✅ | 1 |
| BHV-027 | Save | Preserve (DEV-008 under review) | ✅ | 2 |
| BHV-028 | Save | Preserve | ✅ | 2 |
| BHV-029 | Save | Preserve (DEV-013 proposed) | ✅ | 2 |
| BHV-030 | Download | Preserve | ✅ | 6 |
| BHV-031 | Download | DEV-002 | ✅ | 2 |
| BHV-050 | Download | DEV-012 | ✅ | 1 |
| BHV-032 | Download | Preserve | ✅ | 1 |
| BHV-033 | Bulk | Preserve | ✅ | 2 |
| BHV-034 | Bulk | Preserve | ✅ | 2 |
| BHV-035 | Bulk | Preserve | ✅ | 1 |
| BHV-036 | Bulk | Preserve | ✅ | 2 |
| BHV-037 | Admin | Preserve | ✅ | 1 |
| BHV-038 | Admin | Preserve | ✅ | 4 |
| BHV-039 | Admin | Preserve (DEV-009 adds password on create) | ✅ | 3 |
| BHV-040 | Admin | Preserve (*decide in W5.S2*; DEV-015 proposed) | ✅ | 3 |
| BHV-041 | Admin | Preserve in HTML waves; internal detail afterwards | ✅ | 1 |
| BHV-042 | Admin | Preserve | ✅ | 2 |
| BHV-043 | Errors | Preserve | ✅ | 2 |
| BHV-044 | Layout | Preserve (minus BUG-005 link) | ✅ | 1 |
| BHV-045 | Source viewer | Retire (DEV-003) | ✅ | 5 |
| BHV-046 | Data | DEV-006 | ⬜ | 1 |
| BHV-047 | Security | DEV-005 | ➖ | 0 |
| BHV-048 | URLs | Preserve until DEV-011 | ✅ | 2 |
| BHV-049 | Locale | Preserve | ✅ | 4 |

### Deviations implemented (these differ from baseline/wave-0 on purpose)

- DEV-001: BHV-003 Blank username and password are refused, naming both fields [html] ✅
- DEV-001: BHV-003 A blank password is refused, naming the password [html] ✅
- DEV-001: BHV-004 An unknown username is refused with the reason [html] ✅
- DEV-001: BHV-005 A wrong password is refused with the reason [html] ✅

### Known legacy defects asserted as-is

- BUG-009: BHV-014 A person added on the admin page can't log in: server error [html] ✅
- BUG-022: BHV-020 The add form defaults priority to Medium and selects no status [html] ✅
- BUG-022: BHV-020 A bug saved from the add form as it comes has no status [html] ✅
- BUG-023: BHV-029 A rejected save still changes the bug [html] ✅
- BUG-017: BHV-050 A non-Latin-1 file name round-trips, but the download carries no name [html] ✅
- BUG-024: BHV-040 Saving a bug whose component was deleted moves it to the first component [html] ✅
