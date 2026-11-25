@AGENTS.md
@.agents/rules/docs-first.md
@.agents/rules/use-skills.md
@.agents/rules/demo-ui-first.md

Backend package layout: follow "Backend module layout" in AGENTS.md. Other modules may import
only `<module>.api` and `<module>.event`, never anything under `<module>.internal`.
