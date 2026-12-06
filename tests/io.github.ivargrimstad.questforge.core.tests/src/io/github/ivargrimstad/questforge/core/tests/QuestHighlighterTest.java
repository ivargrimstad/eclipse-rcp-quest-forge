/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.core.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import io.github.ivargrimstad.questforge.core.QuestHighlighter;
import io.github.ivargrimstad.questforge.core.QuestHighlighter.Segment;

class QuestHighlighterTest {

    /** Renders the segments as {@code TOKEN[text]} for readable assertions. */
    private static String render(String line) {
        List<Segment> segments = QuestHighlighter.highlight(line);
        return segments.stream().map(s -> s.token() + "[" + line.substring(s.start(), s.end()) + "]")
                .collect(Collectors.joining(" "));
    }

    @Test
    void highlightsEncounterHeadings() {
        assertEquals("HEADING_PUNCTUATION[##] ENCOUNTER_KEYWORD[Encounter:] ENCOUNTER_NAME[ Rats in the Reeds]",
                render("## Encounter: Rats in the Reeds"));
        assertEquals("HEADING_PUNCTUATION[#] HEADING[The Great Breadcrumb Heist]", render("# The Great Breadcrumb Heist"));
    }

    @Test
    void highlightsFoeLines() {
        assertEquals("LABEL[foes:] NUMBER[3] OPERATOR[x] FOE[Rat Bandit] OPERATOR[threat] NUMBER[1/4]",
                render("foes: 3x Rat Bandit (threat 1/4)"));
    }

    @Test
    void highlightsInlineMarkup() {
        assertEquals("LIST[- ] DICE[d20+2] OPERATOR[DC 12] NPC[@old-quackers]",
                render("- Perception check: d20+2 vs DC 12, ask @old-quackers"));
        assertEquals("LABEL[Read aloud] STRING[\"Halt!\"] ITALIC[*quack*]", render("Read aloud: \"Halt!\" *quack*"));
        assertEquals("BOLD[**Loot**] DICE[d%]", render("**Loot** d% chance"));
        assertEquals("QUOTE[> The pond is calm. d20]", render("> The pond is calm. d20"));
        assertEquals("", render("plain words, 2d6x not dice"));
    }
}
