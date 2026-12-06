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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.ivargrimstad.questforge.core.Difficulty;
import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.core.Encounter;
import io.github.ivargrimstad.questforge.core.EncounterAssessment;
import io.github.ivargrimstad.questforge.core.Foe;
import io.github.ivargrimstad.questforge.core.NpcMention;
import io.github.ivargrimstad.questforge.core.QuestDiagnostic;
import io.github.ivargrimstad.questforge.core.QuestDiagnostic.Severity;
import io.github.ivargrimstad.questforge.core.QuestModel;
import io.github.ivargrimstad.questforge.core.QuestValidator;

class QuestModelTest {

    private static final String SESSION = """
            # The Great Breadcrumb Heist
            ## Scene: The Soggy Crust Tavern
            @madame-mallard waddles in. @mystery-guest follows.
            Instinct check: d20+1 vs DC 13

            ## Encounter: Ambush on the Lily Pads
            foes: 4x Rat Bandit (threat 1/4), 1x Snapping Turtle (threat 4)
            Rat Bandit bite: d6+1.

            ## Encounter: The Heron's Shadow
            foes: 1x Lord Stiltwood (threat 8), 2x Heron Squire (threat 2), 1x Mosquito Swarm (threat 1/2)

            ## Encounter: Empty Pond

            ## Encounter: Typo Trouble
            foes: 2 Rat Bandit, 1x Grumpy Frog (threat 1/2)
            Roll a d7 for luck.
            """;

    private static DuckSheet duck(int level) {
        DuckSheet duck = new DuckSheet();
        duck.level = level;
        return duck;
    }

    private static final List<DuckSheet> PARTY = List.of(duck(3), duck(2), duck(3), duck(2));

    @Test
    void parsesThreat() {
        assertEquals(0.25, QuestModel.parseThreat("1/4"));
        assertEquals(4.0, QuestModel.parseThreat("4"));
        assertEquals(0.0, QuestModel.parseThreat("1/0"));
        assertEquals(0.0, QuestModel.parseThreat("x"));
    }

    @Test
    void parsesFoes() {
        List<Foe> foes = QuestModel.parseFoes("4x Rat Bandit (threat 1/4), 1x Snapping Turtle (threat 4), nonsense");
        assertEquals(List.of(new Foe(4, "Rat Bandit", 0.25, "1/4"), new Foe(1, "Snapping Turtle", 4, "4")), foes);
    }

    @Test
    void parsesEncounters() {
        List<Encounter> encounters = QuestModel.parseEncounters(SESSION);
        assertEquals(List.of("Ambush on the Lily Pads", "The Heron's Shadow", "Empty Pond", "Typo Trouble"),
                encounters.stream().map(Encounter::name).toList());
        Encounter ambush = encounters.get(0);
        assertEquals(5, ambush.line());
        assertEquals(6, ambush.foesLine());
        assertEquals(2, ambush.foes().size());
        assertTrue(encounters.get(2).foes().isEmpty());
    }

    @Test
    void assessesEncounters() {
        List<Encounter> encounters = QuestModel.parseEncounters(SESSION);
        EncounterAssessment ambush = QuestModel.assessEncounter(encounters.get(0), PARTY);
        assertEquals(5.0, ambush.threat());
        assertEquals(10, ambush.partyPower());
        assertEquals(Difficulty.FAIR, ambush.difficulty());
        assertEquals(Difficulty.DEADLY, QuestModel.assessEncounter(encounters.get(1), PARTY).difficulty());
        // A weaker party (power 6) finds the same ambush hard
        assertEquals(Difficulty.HARD, QuestModel.assessEncounter(encounters.get(0), List.of(duck(2), duck(2), duck(1), duck(1))).difficulty());
    }

    @Test
    void findsMentions() {
        List<NpcMention> mentions = QuestModel.findMentions(SESSION);
        assertEquals(new NpcMention("madame-mallard", 2, 0, 15), mentions.get(0));
        assertEquals("mystery-guest", mentions.get(1).slug());
    }

    @Test
    void validatesASession() {
        Set<String> npcs = Set.of("madame-mallard");
        List<QuestDiagnostic> diagnostics = QuestValidator.validate(SESSION, PARTY, npcs::contains);
        List<String> codes = diagnostics.stream().map(QuestDiagnostic::code).toList();
        assertEquals(List.of("deadly-encounter", "empty-encounter", "trivial-encounter", "bad-foe", "unknown-npc", "odd-die"), codes);

        QuestDiagnostic deadly = diagnostics.get(0);
        assertEquals(Severity.ERROR, deadly.severity());
        assertEquals(9, deadly.line());
        assertEquals("Encounter 'The Heron's Shadow' is DEADLY for the party (threat 12.5 vs. party power 10). Expect lost feathers.",
                deadly.message());

        QuestDiagnostic badFoe = diagnostics.get(3);
        assertEquals(15, badFoe.line());
        assertEquals(6, badFoe.start());
        assertEquals(18, badFoe.end());

        QuestDiagnostic unknown = diagnostics.get(4);
        assertEquals("Unknown NPC @mystery-guest: there is no npcs/mystery-guest.quest dossier.", unknown.message());

        // Without a party there is no balance check; without dossiers no NPC check
        List<String> withoutParty = QuestValidator.validate(SESSION, List.of(), null).stream().map(QuestDiagnostic::code).toList();
        assertEquals(List.of("empty-encounter", "bad-foe", "odd-die"), withoutParty);
    }

    @Test
    void helpers() {
        assertEquals("🐀", QuestModel.foeEmoji("Rat Bandit"));
        assertEquals("👹", QuestModel.foeEmoji("Gristle"));
        assertEquals("Madame Mallard", QuestModel.slugToName("madame-mallard"));
        assertEquals("3", QuestModel.formatNumber(3.0));
        assertEquals("0.25", QuestModel.formatNumber(0.25));
    }

    @Test
    void normalizesDuckSheets() {
        DuckSheet sheet = new DuckSheet();
        sheet.abilities = new java.util.LinkedHashMap<>(java.util.Map.of("wits", 18));
        sheet.traits = null;
        sheet.normalize();
        assertEquals(List.of("beak", "waddle", "down", "wits", "instinct", "quack"), List.copyOf(sheet.abilities.keySet()));
        assertEquals(18, sheet.abilities.get("wits"));
        assertEquals(10, sheet.abilities.get("beak"));
        assertTrue(sheet.traits.isEmpty());
    }
}
