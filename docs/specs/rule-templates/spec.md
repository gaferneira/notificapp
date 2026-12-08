# rule-templates Specification

## Purpose

Defines the rule template gallery: browsing curated starter rules, filtering by category, and opening one in the editor.

## Requirements

### Requirement: Template gallery
The gallery SHALL show a title, a one-line subtitle explaining that nothing is saved until Save, a single-select category chip row ("All" first, then each category in catalog order) that stays fixed above the list, and one card per template showing its category, name and description. A pinned "Create rule from scratch" action SHALL stay at the bottom. Selecting a chip filters the list to that category; "All" clears the filter.

#### Scenario: Category filter
- GIVEN the gallery with "All" selected
- WHEN the user selects the "Finance" chip
- THEN only Finance templates are listed and the chip is shown selected

### Requirement: Relevance and status
Templates SHALL be ordered by local relevance (see "Rule Templates" in `docs/capabilities.md`): a card whose template would have matched recent notifications shows "Matches N of your recent notifications"; a template the user already added shows "Added" and sinks to the end.

### Requirement: Opening a template
Tapping a card SHALL open the rule editor pre-populated and unsaved; "Create rule from scratch" SHALL open a blank editor. The gallery stays on the back stack: backing out of (or saving from) the editor returns to the gallery, and its back arrow returns to the previous screen.

#### Scenario: Template selected
- WHEN the user taps a template card
- THEN the editor opens with that template's content and nothing is persisted until Save
