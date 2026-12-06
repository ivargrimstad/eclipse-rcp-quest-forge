/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.core.DiceRoll;
import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.ui.campaign.NpcDossier;

/** The NPC tools against a small pretend campaign. */
class NpcToolsTest {

    private final List<String> rolls = new ArrayList<>();

    private final NpcWorld world = new NpcWorld() {
        private final List<NpcDossier> npcs = List.of(
                new NpcDossier("grimble-featherbottom", null, "Grimble Featherbottom", "A nervous miller", "# Grimble\nSecrets: ate the bread"),
                new NpcDossier("madame-mallard", null, "Madame Mallard", "Runs the tea house", "# Madame Mallard"));

        @Override
        public List<NpcDossier> npcs() {
            return npcs;
        }

        @Override
        public Optional<NpcDossier> findNpc(String slugOrName) {
            return npcs.stream().filter(n -> n.slug().equals(slugOrName) || n.name().equalsIgnoreCase(slugOrName)).findFirst();
        }

        @Override
        public List<DuckSheet> party() {
            DuckSheet pip = new DuckSheet();
            pip.name = "Pip Puddlefoot";
            pip.species = "Mallard";
            pip.calling = "Rogue";
            pip.level = 2;
            pip.hp = 9;
            pip.maxHp = 12;
            pip.abilities.put("waddle", 16);
            pip.traits.add("Sticky beak");
            return List.of(pip.normalize());
        }

        @Override
        public Optional<DiceRoll> roll(String notation, String who) {
            rolls.add(who + ": " + notation);
            return Dice.parse(notation).map(e -> Dice.roll(e, () -> 0.5));
        }
    };

    private final NpcTools tools = new NpcTools(world);

    @Test
    void listsNpcs() {
        NpcTools.Result result = tools.run(NpcTools.LIST_NPCS, Map.of(), "{}");
        assertFalse(result.error());
        assertTrue(result.content().startsWith("[\n  {\n    \"slug\": \"grimble-featherbottom\",\n    \"name\": \"Grimble Featherbottom\""),
                result.content());
    }

    @Test
    void readsDossiers() {
        assertEquals("# Madame Mallard", tools.run(NpcTools.GET_NPC, Map.of("npc", "madame-mallard"), "").content());
        assertEquals("No NPC named \"heron\". Known NPCs: grimble-featherbottom, madame-mallard",
                tools.run(NpcTools.GET_NPC, Map.of("npc", "heron"), "").content());
    }

    @Test
    void describesTheParty() {
        String party = tools.run(NpcTools.GET_PARTY, Map.of(), "{}").content();
        assertTrue(party.contains("\"hp\": \"9/12\""), party);
        assertTrue(party.contains("\"Waddle\": \"+3\""), party);
        assertTrue(party.contains("\"Beak\": \"+0\""), party);
    }

    @Test
    void rollsDiceInTheDiceLog() {
        NpcTools.Result result = tools.run(NpcTools.ROLL_DICE, Map.of("notation", "d20+3", "who", "Grimble (Insight)"), "");
        assertFalse(result.error());
        assertTrue(result.content().contains("\"total\": 14"), result.content());
        assertEquals(List.of("Grimble (Insight): d20+3"), rolls);
        assertEquals("\"banana\" is not valid dice notation.",
                tools.run(NpcTools.ROLL_DICE, Map.of("notation", "banana"), "").content());
    }

    @Test
    void refusesBadInput() {
        NpcTools.Result missing = tools.run(NpcTools.GET_NPC, Map.of(), "{}");
        assertTrue(missing.error());
        assertTrue(missing.content().contains("\"INVALID_JSON\": \"{}\""), missing.content());
        NpcTools.Result wrongType = tools.run(NpcTools.ROLL_DICE, Map.of("notation", 20), "{\"notation\": 20}");
        assertTrue(wrongType.error());
        assertTrue(tools.run(NpcTools.ROLL_DICE, null, "{\"notation\": \"d2").error());
        assertTrue(rolls.isEmpty());
    }

    @Test
    void labelsCalls() {
        assertEquals("🎲 Rolling Grimble (Insight): d20+3",
                NpcTools.label(NpcTools.ROLL_DICE, Map.of("notation", "d20+3", "who", "Grimble (Insight)")));
        assertEquals("📜 Reading the dossier of madame-mallard", NpcTools.label(NpcTools.GET_NPC, Map.of("npc", "madame-mallard")));
    }
}
