# Engineering handbook toolchain

The [reader](../../docs/handbook/index.html), print edition, SVG diagrams, atlas and handbook index are generated. Edit the numbered Markdown chapters and the two appendix sources. Keep references relative to the chapter. The book describes revision e95f56f. Update the edition label and review the claims when changing its scope.

## Build and verify

Use the repository Node toolchain. With the locked web dependencies installed, install the matching Playwright Chromium runtime if it is missing. Run from the repository root.

```sh
npm ci --prefix web
node web/node_modules/playwright/cli.js install chromium
node scripts/handbook/build.cjs
node scripts/handbook/build.cjs --check
```

The build needs no running application, broker or database. It reads the stored observations. Chromium prints the local HTML with A4 rules, internal destinations and a document outline. Typography depends on the available fonts. The current edition was rendered on Windows with Georgia, Segoe UI, Arial and Consolas. Check the print fit on other hosts. Export timestamps can change the PDF bytes.

The check command leaves files in place. It compares all generated text and diagrams, checks the combined SHA-256 of HTML followed by PDF, counts pages, validates relative source targets and internal destinations, exercises search and the Atlas dialog, checks narrow and wide layouts, decodes images and checks every sheet for overflow. Open a rendered copy after visual changes. Mechanical bounds do not prove readability.

## Authoring contract

- One level-one heading, a lead paragraph, then level-two headings, paragraphs, ordered lists, tables, SVG references, fenced examples or callouts. Separate blocks with a blank line. The final horizontal rule introduces a line of repository links.
- The small renderer accepts this subset only. It is intended for trusted repository content. Keep figure identifiers stable and avoid embedded HTML.
- Edit the diagram definitions in [figures.cjs](figures.cjs). Numbers in the four charts come from the original reports and JSON receipts. Inspect the protocol and sample definitions before updating an input.
- The [atlas](../../docs/handbook/atlas.md) recognises the current literal Spring mapping annotations, two security actions, Gradle project references and table declarations. It is a navigation aid. Framework-managed endpoints such as health, generated routes, dynamically composed paths and runtime grants require separate inspection.
- No application dependency is introduced. Handbooks do not change signed evidence or Git tags. The digest detects drift. It cannot authenticate the author.
