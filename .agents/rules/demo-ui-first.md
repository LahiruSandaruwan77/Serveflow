# Rule: Demo UI first (mandatory for all frontend work)

`design/demo-ui/` (the Figma-made prototype) is Serveflow's design source of truth.

Before building or changing any component, page, screen, dashboard, dialog or state:

1. **Check Demo UI first.** Open `.agents/skills/demo-ui-reference/SKILL.md` and look the
   design up in `design/demo-ui/src/App.tsx` and its CSS.
2. **If it exists there:** port that design into `frontend/`. Keep its layout, spacing,
   colors, radius, typography, icons, states and responsive behaviour.
3. **If it does not exist:** build it in the same design pattern, using the Demo UI
   tokens (`--sf-*`) and existing primitives. No new palette, font or visual style.
4. **Record it in the PR:** "ported from Demo UI: `<Component>`" or
   "new, follows Demo UI pattern of `<Component>`".

Demo UI is reference only: never import from it, and never edit it to match the app.
When another design skill conflicts with Demo UI's look, Demo UI wins.
