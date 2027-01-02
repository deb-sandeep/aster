# Feature list: ai-hub

> Format: see [Feature enhancements README](README.md)

| Feature | What it does |
|---------|--------------|
| [Hub](#hub) | One place through which every application at home uses AI models |
| [Speech](#speech) | Writes down what somebody says, while they speak or from a recording |
| [Help](#help) | A manual in the hub itself |
| [Tables](#tables) | Sorting and filtering in the column headers |

## Hub

Gateways, models, applications with keys, routing, audit, costs and the live dashboard.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2027-01-01 | **First version.** Deployed as 1.0.0. | [feature-design](2027-01-01/hub/feature-design.md), [api-changes](2027-01-01/hub/api-changes.md) |
| 2027-01-01 | **Clear messages for edited JSON**, ai-hub 1.1.0. All wrong settings at once, with their place and a suggestion, and the line of a syntax error. | None. See `ShapeChecker` and `json-check.ts` |
| 2027-01-01 | **Keys made easier**, ai-hub 1.1.0. The first key comes with the application, and **Replace** makes a second one. Each is still shown only once. | None |
| 2027-01-01 | **Formatted answers** on Try it and in the audit, ai-hub 1.1.0. Markdown, JSON or raw, with the format recognized. Nothing in a reply is trusted: no HTML, no pictures. | None. See `reply-view` |
| 2027-01-01 | **Audit: search, pages and deleting**, ai-hub 1.1.0. What people did moved there from the settings. Both lists have a search over all columns and pages of 50. Entries can be selected and deleted. | [feature-design](2027-01-01/table-controls/feature-design.md) |
| 2027-01-02 | **Gateways and models: those not in use**, ai-hub 1.2.0. They are grey, and a button in the toolbar hides them. Remembered for each user. Every reference to one of them has the badge **not active**. | None |
| 2027-01-02 | **A button that copies a new key**, ai-hub 1.2.1. "I have it" is now "Hide the key", since it copies nothing. | None |

## Speech

Speech to text with Whisper, for applications with a microphone.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2027-01-02 | **Whisper as a gateway, recordings and live dictation**, ai-hub 1.3.0. A microphone on Try it, and a small script that other applications copy. Recordings are kept in the audit. Needs gateway 1.5.5. | [feature-design](2027-01-02/dictation/feature-design.md), [api-changes](2027-01-02/dictation/api-changes.md), [deploy-notes](2027-01-02/dictation/deploy-notes.md) |

## Help

What each page does, its options, and how to use it.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2027-01-01 | **First version**, ai-hub 1.1.0. | [feature-design](2027-01-01/help/feature-design.md) |

## Tables

How the tables of the hub's pages are used.

| Date | Enhancement | Files |
|------|-------------|-------|
| 2027-01-01 | **Sorting and filtering** in the column headers, ai-hub 1.1.0. | [feature-design](2027-01-01/table-controls/feature-design.md) |
| 2027-01-01 | **Brighter pages, darker text, and dialogs that fit their content**, ai-hub 1.1.0, with client core 1.8.0. | [api-changes](../../../../core/docs/feature-enhancements/2027-01-01/colours/api-changes.md) of core |
