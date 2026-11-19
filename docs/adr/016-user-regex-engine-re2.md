# ADR 016 – User-Written Regex Runs on RE2/J

## Status
Accepted

## Context
A rule can carry regular expressions written by the user (or imported from a shared rule): `REGEX_MATCH` conditions and `RegexPattern` extraction fields. All of them go through `core/extraction/UserRegex`. A backtracking engine lets a pattern such as `(a+)+$` or `(.*a){25}$` take exponential time, which would freeze the notification listener.

The first defense was a deadline checked inside a `CharSequence` wrapper around the subject. That works on the JVM, where `java.util.regex` reads characters through `CharSequence.charAt`. It does not work on Android: `Matcher.resetForInput` hands the text to `com.android.icu.util.regex.MatcherNative.setInput` as a `String` and matching runs in native ICU, so the wrapper is never consulted. The unit tests passed while a real device stayed exposed.

## Decision
User-written patterns run on [RE2/J](https://github.com/google/re2j) (`com.google.re2j:re2j`), a pure-Java port of RE2 that guarantees matching time linear in the subject. Go-style BSD license, no reflection, no native code (F-Droid compatible).

- `UserRegex` is the only place that compiles user patterns (bounded LRU cache of `com.google.re2j.Pattern`, case-insensitive via `Pattern.CASE_INSENSITIVE`). The deadline wrapper and the `TimedOut` outcome are removed.
- `UserRegex.validate` separates **Unsupported** syntax (lookarounds, backreferences, possessive quantifiers, atomic groups) from a plain **Invalid** pattern. The condition editor, the Add Field editor and rule import use it to show "Lookarounds and backreferences aren't supported. Try a capture group instead."
- `StackOverflowError` is still caught defensively (the parser can recurse on extreme nesting) and maps to `TooComplex`.
- Built-in detectors (smart amount/date/number/time/code, `contains_word`'s escaped pattern) keep `kotlin.text.Regex`: they are written by us and reviewed.

## Consequences
**Positive:**
- A catastrophic pattern from a shared rule cannot hang the listener on any device.
- No timing-dependent behavior or flaky tests.

**Negative:**
- User patterns use RE2 syntax ([reference](https://github.com/google/re2/wiki/Syntax)): no lookarounds, no backreferences, no possessive/atomic groups. Capture groups cover the common extraction cases.
- One extra dependency (~200 KB).

## Alternatives considered
- **Deadline `CharSequence`** (previous approach): never consulted on Android, gives false safety.
- **Worker thread with a timeout:** a native ICU match cannot be interrupted, so the thread would keep burning CPU and leak.
- **Static pattern heuristics** (reject nested quantifiers): incomplete and rejects legitimate patterns while missing others.
