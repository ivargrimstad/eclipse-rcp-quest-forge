# 🦆 Quest Forge for Eclipse RCP

A game master's workbench for duck-themed tabletop role-playing games, built on the
[Eclipse Rich Client Platform](https://github.com/eclipse-platform). It is a port of the
[Theia Quest Forge](https://github.com/ivargrimstad/theia-quest-forge) app and shows the same thing
from the Eclipse side: the platform is a toolkit for domain-specific tools, not only an IDE.

The sample campaign, **The Great Breadcrumb Heist**, is in
[`bundles/io.github.ivargrimstad.questforge.campaign/campaign`](bundles/io.github.ivargrimstad.questforge.campaign/campaign).

## Build and run

You need Java 21 or newer and Maven 3.9 or newer. The build uses [Eclipse Tycho](https://github.com/eclipse-tycho/tycho)
and Eclipse 4.41.

```bash
mvn verify -Plocal     # builds, tests and packages Quest Forge for this computer only (faster)
mvn verify             # builds the product for macOS, Linux and Windows
```

The finished app is in `products/io.github.ivargrimstad.questforge.product/target/products/`, as
an archive and unpacked. On macOS, start it with:

```bash
open "products/io.github.ivargrimstad.questforge.product/target/products/io.github.ivargrimstad.questforge.product/macosx/cocoa/aarch64/Quest Forge.app"
```

The app doesn't include a Java runtime. It uses the Java 21+ it finds through `JAVA_HOME` or the
`PATH`.

On first start, Quest Forge copies the sample campaign to
`~/Documents/Quest Forge/The Great Breadcrumb Heist` and opens the first session. After that it
reopens your campaign and the editors you had open. To open another campaign folder, start it with
`-Dquestforge.campaign=/path/to/folder` or set `QUEST_FORGE_CAMPAIGN`.

Quest Forge keeps its settings, window layout and secure storage in `~/.quest-forge`. The campaign
folder stays a normal folder that you can back up or share. Eclipse only adds a small `.project`
file to it.

To work on the code, import the projects into the Eclipse IDE for RCP and RAP Developers, open
[`releng/questforge.target`](releng/questforge.target) and click **Set as Active Target Platform**.

### AI setup

The NPC Chat uses Claude (`claude-opus-5-5`) through the
[Anthropic Java SDK](https://github.com/anthropics/anthropic-sdk-java). Connect it in one of these
ways:

- Run `ant auth login` in a terminal. It signs you in with a Claude Console account in the
  browser, so you don't need to create a key. Quest Forge picks the sign-in up automatically.
- **Quest → Set Anthropic API Key…** in the app. The key goes into an Eclipse secure storage in
  `~/.quest-forge/secure_storage`, encrypted with a password from the OS keychain where one is
  available.
- Set `ANTHROPIC_API_KEY`. An app started from Finder or the Dock doesn't see variables from your
  shell profile, so start it from a terminal in that case.

The agent streams its answers, uses prompt caching and runs its tools itself (it reads dossiers,
looks up the party and rolls NPC checks into the Dice Log). It opts in to server-side fallbacks:
if a safety classifier declines a request, the API retries it on the fallback model Anthropic
recommends instead of stopping.

## What's inside

| Feature | Eclipse API it shows | Source |
|---|---|---|
| `.quest` language: headings, dice, NPC mentions, encounters | `PresentationReconciler` with a token scanner that ports the Theia TextMate grammar | [`QuestHighlighter`](bundles/io.github.ivargrimstad.questforge.core/src/io/github/ivargrimstad/questforge/core/QuestHighlighter.java), [`editor/`](bundles/io.github.ivargrimstad.questforge.ui/src/io/github/ivargrimstad/questforge/ui/editor) |
| Hover a die to roll it, 🎲 and ⚔️ code minings, `@` NPC completion, `encounter` and `check` snippets | `ITextHover`, `ICodeMiningProvider`, `IContentAssistProcessor`, linked mode | [`editor/`](bundles/io.github.ivargrimstad.questforge.ui/src/io/github/ivargrimstad/questforge/ui/editor) |
| Dice Log and the last roll in the status bar | `MessageConsole`, status line contributions | [`dice/DiceLog.java`](bundles/io.github.ivargrimstad.questforge.ui/src/io/github/ivargrimstad/questforge/ui/dice/DiceLog.java), [`app/StatusItems.java`](bundles/io.github.ivargrimstad.questforge.ui/src/io/github/ivargrimstad/questforge/ui/app/StatusItems.java) |
| Encounter validator: deadly, hard and trivial fights, unknown NPCs, odd dice | Problem markers, shown in the Problems view and as squiggles, updated by a reconciler as you type | [`validator/`](bundles/io.github.ivargrimstad.questforge.ui/src/io/github/ivargrimstad/questforge/ui/validator), [`QuestValidator`](bundles/io.github.ivargrimstad.questforge.core/src/io/github/ivargrimstad/questforge/core/QuestValidator.java) |
| Initiative tracker with turn order, HP and round counter | `ViewPart`, commands, handlers, key bindings, menus | [`initiative/`](bundles/io.github.ivargrimstad.questforge.ui/src/io/github/ivargrimstad/questforge/ui/initiative) |
| Duck sheets: a form editor for `*.duck.json` that auto-saves to the JSON file | `FormEditor` with a form page and a text page on one document | [`sheets/`](bundles/io.github.ivargrimstad.questforge.ui/src/io/github/ivargrimstad/questforge/ui/sheets) |
| NPC Chat that reads dossiers, looks up the party and rolls NPC checks | A view and the Anthropic Java SDK, wrapped as OSGi bundles by the target platform | [`npc/`](bundles/io.github.ivargrimstad.questforge.npc/src/io/github/ivargrimstad/questforge/npc) |
| "Pond at Dusk" theme, Quest menu, no IDE clutter | E4 CSS theme, `WorkbenchAdvisor`, `ActionBarAdvisor`, product branding | [`css/`](bundles/io.github.ivargrimstad.questforge.ui/css), [`app/`](bundles/io.github.ivargrimstad.questforge.ui/src/io/github/ivargrimstad/questforge/ui/app) |
| Sample campaign seeded to `~/Documents/Quest Forge` | Bundle entries, linked workspace project | [`app/CampaignSetup.java`](bundles/io.github.ivargrimstad.questforge.ui/src/io/github/ivargrimstad/questforge/ui/app/CampaignSetup.java) |

## 5-minute demo script

1. **The pitch.** "This is Eclipse, and it is not an IDE." Point at the Quest menu, the theme
   and the absence of Run, Debug and Git.
2. **Dice.** In `sessions/01-the-great-breadcrumb-heist.quest`, hover `d20+1` to preview a roll.
   Then click a 🎲 code mining and watch the **Dice Log** and the status bar. Roll `3dQ`, the
   Quack Die, with **Quest → Roll Dice…**.
3. **Validation.** Open the Problems view: *The Heron's Shadow* is **DEADLY**. Delete one
   `Heron Squire` from the `foes:` line and the error drops to a warning as you type.
   Press `Cmd/Ctrl+Z` to undo.
4. **Cross-file reactions.** Open `party/sir-waddlesworth.duck.json`, which opens as a form,
   and click **+** next to the level. The encounter becomes "hard" and the code mining label
   updates. Open the **{ } JSON** tab to show it's the same file.
5. **Combat.** Click **⚔️ Start encounter** above an encounter. The initiative tracker fills,
   the Dice Log shows the order, and `Cmd/Ctrl+Alt+N` or the status bar advances turns.
   Shift-click `−` to deal 5 damage.
6. **AI.** In the NPC Chat (`Cmd/Ctrl+Alt+T`), ask *"Grimble, where did you get these royal
   crumbs?"* Then try *"Pip tries to con Madame Mallard into handing over her vault key."* The
   agent loads the dossier, rolls the NPC's Insight check, which shows up in the Dice Log, and
   guards the secrets.

Keyboard: `Cmd/Ctrl+Alt+R` rolls dice, `Cmd/Ctrl+Alt+N` moves to the next turn, `Cmd/Ctrl+Alt+T`
opens the NPC Chat and `Ctrl+Space` completes NPCs, party members and snippets.

## Project layout

```
bundles/
  io.github.ivargrimstad.questforge.core       dice engine, .quest parser, validator, highlighter (no UI)
  io.github.ivargrimstad.questforge.campaign   the sample campaign
  io.github.ivargrimstad.questforge.ui         the application, theme, editors, views and services
  io.github.ivargrimstad.questforge.npc        the NPC Chat and its agent
tests/                                         JUnit 5 tests, run by Tycho in OSGi
features/io.github.ivargrimstad.questforge.feature
products/io.github.ivargrimstad.questforge.product
releng/questforge.target                       Eclipse 4.41 plus the Anthropic SDK from Maven Central
```

## License

Copyright (C) 2026 Ivar Grimstad and others.

Quest Forge is licensed under the [Eclipse Public License 2.0](LICENSE)
(`SPDX-License-Identifier: EPL-2.0`). This covers the source code, the sample campaign and the
icons.
