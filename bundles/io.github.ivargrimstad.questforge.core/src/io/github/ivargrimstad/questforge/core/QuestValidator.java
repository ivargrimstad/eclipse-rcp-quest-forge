/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.core;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.regex.Matcher;

import io.github.ivargrimstad.questforge.core.QuestDiagnostic.Severity;

/**
 * Checks {@code .quest} files: deadly or empty encounters, unreadable foe lines, unknown NPCs and suspicious dice.
 */
public final class QuestValidator {

    private QuestValidator() {
    }

    /**
     * @param text       the content of the {@code .quest} file
     * @param party      the party of ducks; balance is not checked when it is empty
     * @param knownNpc   tells whether an {@code @slug} mention has a dossier; {@code null} skips the NPC check
     *                   (dossiers themselves may mention anyone, and there is nothing to check without dossiers)
     */
    public static List<QuestDiagnostic> validate(String text, List<DuckSheet> party, Predicate<String> knownNpc) {
        List<QuestDiagnostic> diagnostics = new ArrayList<>();
        String[] lines = QuestModel.lines(text);

        // Encounter balance
        for (Encounter encounter : QuestModel.parseEncounters(text)) {
            int line = encounter.line();
            int length = lines[line].length();
            if (encounter.foes().isEmpty()) {
                diagnostics.add(new QuestDiagnostic(line, 0, length, Severity.WARNING,
                        "Encounter '" + encounter.name() + "' has no foes. Add a line like \"foes: 3x Rat Bandit (threat 1/4)\".",
                        "empty-encounter"));
                continue;
            }
            if (party.isEmpty()) {
                continue;
            }
            EncounterAssessment a = QuestModel.assessEncounter(encounter, party);
            String numbers = "threat " + QuestModel.formatNumber(a.threat()) + " vs. party power " + a.partyPower();
            switch (a.difficulty()) {
                case DEADLY -> diagnostics.add(new QuestDiagnostic(line, 0, length, Severity.ERROR,
                        "Encounter '" + encounter.name() + "' is DEADLY for the party (" + numbers + "). Expect lost feathers.",
                        "deadly-encounter"));
                case HARD -> diagnostics.add(new QuestDiagnostic(line, 0, length, Severity.WARNING,
                        "Encounter '" + encounter.name() + "' is hard (" + numbers + "). Keep some bread crumbs handy.",
                        "hard-encounter"));
                case TRIVIAL -> diagnostics.add(new QuestDiagnostic(line, 0, length, Severity.INFO,
                        "Encounter '" + encounter.name() + "' is trivial (" + numbers + "). The ducks may get bored.",
                        "trivial-encounter"));
                case FAIR -> {
                    // A fair fight: nothing to report
                }
            }
        }

        // Unreadable foe entries
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index];
            Matcher foes = QuestModel.FOES_LINE.matcher(line);
            if (!foes.matches()) {
                continue;
            }
            int offset = foes.start(1);
            for (String entry : foes.group(1).split(",", -1)) {
                String trimmed = entry.trim();
                int start = offset + entry.indexOf(trimmed);
                if (!trimmed.isEmpty() && QuestModel.parseFoes(trimmed).isEmpty()) {
                    diagnostics.add(new QuestDiagnostic(index, start, start + trimmed.length(), Severity.ERROR,
                            "Can't read foe \"" + trimmed + "\". Expected something like \"2x Snapping Turtle (threat 2)\".",
                            "bad-foe"));
                }
                offset += entry.length() + 1;
            }
        }

        // Unknown NPCs
        if (knownNpc != null) {
            for (NpcMention mention : QuestModel.findMentions(text)) {
                if (!knownNpc.test(mention.slug())) {
                    diagnostics.add(new QuestDiagnostic(mention.line(), mention.start(), mention.end(), Severity.WARNING,
                            "Unknown NPC @" + mention.slug() + ": there is no npcs/" + mention.slug() + ".quest dossier.",
                            "unknown-npc"));
                }
            }
        }

        // Odd dice
        for (int index = 0; index < lines.length; index++) {
            for (DiceMatch dice : Dice.find(lines[index])) {
                if (!Dice.isStandardDie(dice.expression())) {
                    diagnostics.add(new QuestDiagnostic(index, dice.start(), dice.end(), Severity.INFO,
                            dice.expression().text() + " uses a d" + dice.expression().sidesText() + ", which is not a standard die.",
                            "odd-die"));
                }
            }
        }
        return diagnostics;
    }
}
