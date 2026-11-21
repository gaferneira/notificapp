# ADR 016 – User-Written Regex Runs on RE2/J

## Status
Accepted

## Context
A rule can carry regular expressions written by the user or imported from a shared rule: `REGEX_MATCH` conditions and `RegexPattern` extraction fields. A backtracking engine lets a pattern such as `(a+)+$` take exponential time and freeze the notification listener. A deadline checked inside a `CharSequence` wrapper does not help on Android: `java.util.regex` hands the text to native ICU as a `String`, so the wrapper is never consulted and unit tests on the JVM give false safety.

## Decision
User-written patterns run on [RE2/J](https://github.com/google/re2j) (`com.google.re2j:re2j`), a pure-Java port of RE2 that guarantees matching time linear in the subject (BSD-style license, no reflection, no native code, F-Droid compatible).

- `core/extraction/UserRegex` is the only place that compiles user patterns: a bounded LRU cache of `com.google.re2j.Pattern`, case-insensitive via `Pattern.CASE_INSENSITIVE`. Callers fail closed on any non-success outcome.
- `UserRegex.validate` separates **Unsupported** syntax (lookarounds, backreferences, possessive quantifiers, atomic groups) from a plain **Invalid** pattern. The condition editor, the Add Field editor and rule import use it to show a specific message ("Lookarounds and backreferences aren't supported. Try a capture group instead.").
- `StackOverflowError` is still caught defensively, because the parser can recurse on extreme nesting, and maps to `TooComplex`.
- Built-in detectors (smart amount, date, number, time, code, and `contains_word`'s escaped pattern) use `kotlin.text.Regex`: they are written and reviewed by us.

## Consequences

**Positive:**
- A catastrophic pattern from a shared rule cannot hang the listener on any device.
- No timing-dependent behavior or flaky tests.

**Negative:**
- User patterns use [RE2 syntax](https://github.com/google/re2/wiki/Syntax): no lookarounds, backreferences, or possessive/atomic groups. Capture groups cover the common extraction cases.
- One extra dependency (about 200 KB).

## Alternatives considered
- **Deadline `CharSequence`:** never consulted on Android.
- **Worker thread with a timeout:** a native ICU match cannot be interrupted, so the thread keeps burning CPU and leaks.
- **Static pattern heuristics** (reject nested quantifiers): incomplete; rejects legitimate patterns while missing others.
