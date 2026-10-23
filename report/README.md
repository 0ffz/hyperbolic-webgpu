# Report

## Building

From inside `report/` run:

- Build pdf: `typst watch main.typ`
- Serve website: `typst watch --features html,bundle site.typ site/ --format bundle`
- Build website to `report/site`: `typst compile --features html,bundle site.typ site/ --format bundle`
