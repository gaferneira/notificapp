# rule-conditions Specification

## Purpose

Defines the typed `RuleCondition` families a rule can be gated on — notification-content matching, day-of-week, and time-range — how each family evaluates against a notification/point in time, and how multiple conditions on the same rule combine. The sealed shape is designed so future condition families (e.g. device-state) add a new subtype without changing this evaluation contract.

## Requirements

### Requirement: Sealed condition evaluation is total and fail-closed
`RuleCondition` SHALL be a sealed interface with at least three implementations: `ContentMatchCondition`, `DayOfWeekCondition`, `TimeRangeCondition`. `RuleMatcher` SHALL dispatch each condition to a per-family evaluator and every evaluator SHALL resolve to `true` or `false` for any input — it SHALL NOT throw. A condition that cannot be evaluated SHALL resolve to `false` (fail-closed), never `true`.

#### Scenario: Evaluation never throws
- **WHEN** `RuleMatcher.matches` evaluates any condition in the sealed hierarchy
- **THEN** it returns a boolean and does not throw

### Requirement: Day-of-week matching
`DayOfWeekCondition(days: Set<DayOfWeek>)` SHALL match the notification's arrival time (its capture timestamp read with the UTC offset stored on the notification at capture, never the wall clock at evaluation and never the current device zone) when its `DayOfWeek` is a member of `days`. An empty `days` set SHALL match no day (fail-closed, not "match every day").

#### Scenario: Single day matches
- **WHEN** a `DayOfWeekCondition` contains only `MONDAY` and the notification arrived on Monday
- **THEN** the condition matches

#### Scenario: Multi-day set matches any listed day
- **WHEN** a `DayOfWeekCondition` contains `SATURDAY` and `SUNDAY` and the notification arrived on Sunday
- **THEN** the condition matches

#### Scenario: Non-listed day does not match
- **WHEN** a `DayOfWeekCondition` contains only weekday values and the notification arrived on Saturday
- **THEN** the condition does not match

#### Scenario: Empty day set never matches
- **WHEN** a `DayOfWeekCondition` has an empty `days` set
- **THEN** the condition does not match, regardless of the arrival day

#### Scenario: Every individual day of week is a valid selector
- **WHEN** a `DayOfWeekCondition` contains exactly one of `MONDAY`, `TUESDAY`, `WEDNESDAY`, `THURSDAY`, `FRIDAY`, `SATURDAY`, or `SUNDAY`
- **THEN** it matches only when the arrival day equals that value

### Requirement: Time-range matching, including overnight wrap
`TimeRangeCondition(start: LocalTime, end: LocalTime)` SHALL match when the notification's arrival time of day falls within `[start, end]` inclusive of both boundaries. When `start` is after `end`, the range SHALL be treated as wrapping across midnight, matching any time that is `>= start` OR `<= end`. When `start == end`, the range SHALL match only the exact instant equal to `start`.

#### Scenario: Same-day range matches within bounds
- **WHEN** a `TimeRangeCondition` is `09:00`–`17:00` and the arrival time is `12:00`
- **THEN** the condition matches

#### Scenario: Boundaries are inclusive
- **WHEN** a `TimeRangeCondition` is `09:00`–`17:00` and the arrival time is exactly `09:00` or exactly `17:00`
- **THEN** the condition matches in both cases

#### Scenario: Time outside a same-day range does not match
- **WHEN** a `TimeRangeCondition` is `09:00`–`17:00` and the arrival time is `08:59`
- **THEN** the condition does not match

#### Scenario: Overnight range matches both sides of midnight
- **WHEN** a `TimeRangeCondition` is `22:00`–`06:00` and the arrival time is `23:30`
- **THEN** the condition matches
- **WHEN** the arrival time is instead `05:00`
- **THEN** the condition also matches

#### Scenario: Overnight range excludes the daytime gap
- **WHEN** a `TimeRangeCondition` is `22:00`–`06:00` and the arrival time is `12:00`
- **THEN** the condition does not match

#### Scenario: Degenerate zero-duration range matches only its exact instant
- **WHEN** a `TimeRangeCondition` has `start == end == 08:00`
- **THEN** the condition matches only when the arrival time is exactly `08:00`

### Requirement: Multiple conditions on a rule combine per `conditionLogic`
A rule's conditions combine according to its `conditionLogic` field: `ALL` (AND semantics, the default) or `ANY` (OR semantics). When `conditionLogic = ALL`, all conditions SHALL match for the rule to match. When `conditionLogic = ANY`, at least one condition SHALL match for the rule to match. An empty top-level `conditions` list SHALL match regardless of `conditionLogic` (global rule). A `Group` with no children SHALL evaluate to false (fail-closed) regardless of its combinator, so an empty group never makes an `ANY` rule fire on everything; rule import SHALL reject a rule containing an empty group at any depth (typed `RuleImportFailure.EmptyGroup`).

#### Scenario: ALL combinator — rule matches only when every condition matches
- **WHEN** a rule has `conditionLogic = ALL` and three conditions (day, time, and content), all of which match the current notification/time
- **THEN** the rule matches
- **WHEN** any one of those three conditions fails to match
- **THEN** the rule does not match

#### Scenario: ANY combinator — rule matches when at least one condition matches
- **WHEN** a rule has `conditionLogic = ANY` and three conditions, and exactly one of them matches
- **THEN** the rule matches
- **WHEN** none of the conditions match
- **THEN** the rule does not match

#### Scenario: Empty conditions list matches under both combinators
- **WHEN** a rule has an empty `conditions` list, regardless of whether `conditionLogic` is `ALL` or `ANY`
- **THEN** the rule matches (global rule)

#### Scenario: Empty group never matches
- **WHEN** a rule's condition is a `Group` with no children, under either combinator
- **THEN** the group is false, so an `ANY` rule containing it does not fire on everything

#### Scenario: Default combinator is ALL
- **WHEN** a `Rule` is constructed without explicitly setting `conditionLogic`
- **THEN** its `conditionLogic` defaults to `ALL` and it evaluates with AND semantics (preserving pre-change behavior)

### Requirement: Content-match condition preserves existing behavior
`ContentMatchCondition` SHALL carry the same `field` + `operator` + `values` shape and evaluation semantics that `RuleCondition` had before this change (all existing `MatchingCondition` fields and `MatchingOperator` operators, unchanged). Rules that previously used only content conditions SHALL match identically to their pre-change behavior.

#### Scenario: Content-only rule matches exactly as before
- **WHEN** a rule has only `ContentMatchCondition`s and a notification satisfies the same field/operator/value combination it satisfied before this change
- **THEN** the rule matches, with the same result as the pre-change implementation

#### Scenario: All existing matching operators keep working
- **WHEN** a `ContentMatchCondition` uses any pre-existing `MatchingOperator` (e.g. `CONTAINS`, `EQUALS`, `STARTS_WITH`)
- **THEN** it evaluates using that operator's unchanged semantics

### Requirement: Content-match text semantics
`ContentMatchCondition` SHALL carry `ignoreCase: Boolean` (default `true`). It applies to every operator, including `REGEX_MATCH` (compiled with `IGNORE_CASE`). Before comparing, the notification text and every non-regex condition value SHALL be normalized: Unicode NFC, and NBSP (U+00A0) / narrow NBSP (U+202F) folded to a plain space; the condition value SHALL also be trimmed at match time (storage keeps what the user typed, and the editor trims on confirm). A `REGEX_MATCH` pattern is never rewritten or trimmed, but the text it runs against is normalized.

#### Scenario: Matching is case-insensitive by default
- **WHEN** a `TEXT_CONTENT` `CONTAINS "paid"` condition meets the content `Paid $45.00 to Maria`
- **THEN** the condition matches (and with `ignoreCase = false` it does not)

#### Scenario: Visually identical text compares equal
- **WHEN** the notification contains `co` + `d` + `i` + `g` + `o` with a decomposed accent (NFD) and the value is the composed `código`
- **THEN** the condition matches, and the same holds with the roles swapped
- **WHEN** the notification contains `Verification\u00A0code` and the value is `verification code`
- **THEN** the condition matches

### Requirement: Negated content conditions
`ContentMatchCondition` SHALL carry `negate: Boolean` (default `false`) that inverts the operator's result; there is no `NOT_CONTAINS` operator. A missing title/content is treated as empty text, so a negated condition on a notification without that field matches (e.g. "content does not contain X" matches a title-only notification). A stored or imported legacy `not_contains` operator SHALL load as `CONTAINS` with `negate = true`. The editor exposes negation as part of the operator list: a grouped menu (Text: contains the word, contains, starts with, ends with, equals; Exclude: the "does not ..." twin of each; Advanced: matches / does not match regex) whose entries set `operator` and `negate` together, with no separate invert switch for content conditions; the condition summary uses the inverted phrasing ("does not contain"). New content conditions default to "contains the word" on Title or content; a rule created from a notification keeps its prefilled `contains` (on the title, or on title-or-content when the value is a body line). The "Look in" field picker is ordered Title or content, Title, Content, App name, Package name (advanced).

#### Scenario: Negated contains
- **WHEN** a `CONTAINS "urgent"` condition with `negate = true` meets the content `Weekly digest: 3 new items`
- **THEN** it matches; it does not match `URGENT: server down`

#### Scenario: Negated condition on a missing field
- **WHEN** a negated `TEXT_CONTENT` condition meets a notification whose content is null
- **THEN** it matches

### Requirement: Title-or-content matching field
`MatchingCondition.TITLE_OR_CONTENT` (wire `title_or_content`) SHALL be satisfied when the operator holds for the notification title OR for its content, each evaluated separately; `negate` applies to the combined result ("neither title nor content"). It replaces `RAW_CONTENT`, which still loads from storage and imports as `TITLE_OR_CONTENT`. `Notification.rawContent` remains available to webhooks and search but is no longer a condition field.

#### Scenario: Either field satisfies the condition
- **WHEN** a `TITLE_OR_CONTENT` `CONTAINS "delivered"` condition meets title `Amazon` and content `Your package was delivered`, or title `Package delivered` and content `Left at the door`
- **THEN** it matches in both cases

#### Scenario: Fields are not concatenated
- **WHEN** the title is `Verification`, the content is `code: 4821` and the value is `verification code`
- **THEN** the condition does not match

### Requirement: Whole-word matching operator
`MatchingOperator.CONTAINS_WORD` (wire `contains_word`) SHALL match the value literally (never as a pattern) only where it is not adjacent to a letter, digit or combining mark (Unicode-aware, so accented letters count), honoring `ignoreCase`. A boundary is only enforced on an edge of the value that is itself a word character. Multi-word values are supported. An empty value never matches.

#### Scenario: Whole word versus part of a word
- **WHEN** a `CONTAINS_WORD "pin"` condition meets `Your PIN is 1234`
- **THEN** it matches
- **WHEN** it meets `Your card was pinned` or `Spinning class at 6pm`
- **THEN** it does not match

#### Scenario: Accented letters are word characters
- **WHEN** a `CONTAINS_WORD "código"` condition meets `Tu códigos son 4821`
- **THEN** it does not match

### Requirement: Content-condition validation
The condition editor SHALL reject a blank value and, for `REGEX_MATCH`, a pattern that does not compile, showing an inline error on the value field as the user types (a dedicated message for lookarounds and backreferences) and refusing to save. Rule import SHALL reject the whole rule (typed `RuleImportFailure.BlankConditionValue` / `InvalidRegex` / `UnsupportedRegex`) when any content condition, at any group depth, has a blank value or an invalid regex. A condition that is already stored with an invalid regex still loads and simply never matches.

#### Scenario: Import rejects an invalid regex
- **WHEN** a rule file contains a `regex_match` condition with value `(unclosed`
- **THEN** decoding fails with `InvalidRegex` and nothing is imported

#### Scenario: Regex-looking value on another operator
- **WHEN** a `contains` condition has the value `(unclosed`
- **THEN** it imports and saves normally, because the value is taken literally

### Requirement: User regexes run in linear time on RE2/J
Every user-supplied regular expression (`REGEX_MATCH` conditions and `RegexPattern` extraction fields) SHALL be evaluated through `UserRegex`, which runs RE2/J (RE2 syntax; ADR 016) so matching time is linear in the text regardless of the pattern, and catches `StackOverflowError`. Lookarounds, backreferences and possessive/atomic groups are not supported: `UserRegex.validate` reports them as `Unsupported`, distinct from a plain `Invalid` pattern. A regex condition that is invalid, unsupported or too complex SHALL evaluate to false, also when `negate` is set (fail closed). A regex extraction in that situation SHALL fail (`Invalid regex: ...`, `Unsupported regex syntax ...` or `Pattern too complex`) and never throw.

#### Scenario: Catastrophic pattern under a backtracking engine
- **WHEN** the pattern `(.*a){25}$` or `(a+)+$` runs against 10,000 `a` characters followed by `!`
- **THEN** evaluation finishes quickly with no match (a negated condition is therefore true)

#### Scenario: Lookahead is rejected
- **WHEN** the user types `foo(?=bar)` in a regex condition or the Add Field regex input, or a rule file contains it
- **THEN** the editor shows "Lookarounds and backreferences aren't supported. Try a capture group instead." and refuses to save, and import fails with `RuleImportFailure.UnsupportedRegex`

#### Scenario: Pathologically nested pattern
- **WHEN** a pattern with tens of thousands of nested groups is evaluated
- **THEN** a condition is false and an extraction fails, without crashing

### Requirement: Any-of values

`ContentMatchCondition` SHALL carry `values: List<String>` (non-empty; blank entries are not allowed) instead of a single value. The condition is satisfied when ANY value satisfies the operator; with `negate` it is satisfied only when NONE does. This applies to every operator, including `REGEX_MATCH` (any pattern matches) and `CONTAINS_WORD`. A value whose regex cannot be evaluated (too complex, unsupported, invalid) is skipped when another value matches, and otherwise fails the condition closed even when negated. Storage and wire carry a `values` array; a legacy `value` string decodes to a one-element list. Import rejects (typed `BlankConditionValue`) an empty `values` list or any blank entry, and (`InvalidRegex`) any regex entry that does not compile. The editor takes several values as removable input chips below the input (an add button or Enter adds the typed text; a duplicate is ignored, case-insensitively while ignoring case; the "matches when any of these values does" helper shows only with two or more values; the text still being typed counts as one more value on save; at least one is required); the summary reads `contains 'a' or 'b'`, and for a negated list `does not contain any of 'a', 'b'`.

#### Scenario: Any of several values
- **WHEN** a `contains` condition has values `delivered`, `shipped`, `out for delivery` and the text is "Your parcel is out for delivery"
- **THEN** it matches

#### Scenario: Negated any-of
- **WHEN** a negated `contains` condition has values `newsletter`, `digest` and the text is "Weekly digest"
- **THEN** it does not match

#### Scenario: Legacy single value
- **WHEN** a stored or imported condition has `"value": "otp"`
- **THEN** it loads with `values` = `["otp"]`

### Requirement: Condition sheet shows a live match check
When the rule editor has a sample notification, the condition sheet SHALL show, under the value input (or under the family fields for the others), one line with an icon and text (never colour alone) saying whether the condition as currently filled in matches that notification, recomputed on every change. It SHALL run only the condition being edited through the engine (`RuleEngine.matchesCondition`): content conditions on the notification text; extracted-value conditions after extracting the referenced field from the sample (a failed extraction reads as not matching); day-of-week and time-range conditions against the sample's capture time, worded "Matches when this notification arrived". It SHALL be hidden without a sample and while the condition is incomplete or invalid (no value, invalid regex, no day selected, unparseable operand). The four condition-type chips SHALL lay out as a 2x2 grid, and the disabled "Extracted value" chip SHALL be explained by a caption ("add an Extract data field first").

#### Scenario: Live check follows the input
- **WHEN** the sample's title is "Order shipped" and the user types `shipped`, then `delayed`
- **THEN** the line reads "Matches this notification", then "Doesn't match this notification"

### Requirement: Conditions on extracted values

`RuleCondition.ExtractedValueCondition(id, fieldId, comparator, value, negate)` SHALL compare a value the same rule extracts. Comparators (`ValueComparator`, wire snake_case): NUMBER/CURRENCY `greater_than`, `greater_or_equal`, `less_than`, `less_or_equal`, `equals`; DATE `is_today`, `before`, `after`, `on` (ISO date operand); STRING `contains`, `equals` (ignoring case); BOOLEAN `is_true`, `is_false`; any type `is_present`. Evaluation SHALL parse the extracted text with the shared pure `ExtractedValueParser` (the same number and date parsing the persisted typed columns use), taking the notification's capture day as the reference for relative and yearless dates, so "Arriving tomorrow" is the day after capture. `RuleEngine` SHALL extract the rule's fields before matching only when a condition at any group depth is an `ExtractedValueCondition`; other rules keep matching first and extract only on a match. A condition is false (even with `negate`) when the field is unknown, its extraction failed, the comparator does not fit the field's type, or the value/operand does not parse; `negate` only inverts an evaluable comparison. Storage and wire carry type `extracted_value` (`fieldId`, `comparator`, `value`, `negate`). Import SHALL reject the rule (typed `RuleImportFailure.InvalidExtractedValueCondition`) when `fieldId` is not a field of its `save_data` action, the comparator does not fit the field type, or a numeric/date operand does not parse; identity regeneration on import SHALL remap `fieldId` to the regenerated field ids. The editor SHALL block saving a rule with a condition on a field that no longer exists (an issue on the When step).

#### Scenario: Amount threshold
- **WHEN** a rule has an Amount field (smart amount, CURRENCY) and the condition `Amount > 500`, and the text is "You spent €612.40 at MediaMarkt"
- **THEN** it matches; with "€12.40 at Lidl" it does not

#### Scenario: European number format
- **WHEN** the text is "Compra de 1.234,56 € en El Corte Inglés" and the condition is `Amount >= 1000`
- **THEN** it matches (the extracted value is 1234.56)

#### Scenario: Missing value is never flipped by negate
- **WHEN** the amount field fails to extract and the condition is a negated `greater_than`
- **THEN** the condition is false

#### Scenario: Delivery date
- **WHEN** the text is "Arriving tomorrow" and the condition is `Delivery is today`
- **THEN** it does not match; `Delivery after <today>` matches
