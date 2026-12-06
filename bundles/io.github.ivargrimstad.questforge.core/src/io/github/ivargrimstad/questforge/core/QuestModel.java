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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Quest Forge campaign model and {@code .quest} file parser.
 * <p>
 * A {@code .quest} file is lightweight markdown for game masters:
 *
 * <pre>
 *   ## Encounter: Ambush on the Lily Pads
 *   foes: 4x Rat Bandit (threat 1/4), 1x Snapping Turtle (threat 2)
 * </pre>
 *
 * plus dice notation ({@code d20+2}) and NPC mentions ({@code @madame-mallard}).
 */
public final class QuestModel {

    public static final String DUCK_SHEET_SUFFIX = ".duck.json";
    public static final String QUEST_EXTENSION = "quest";
    public static final String PARTY_FOLDER = "party";
    public static final String NPC_FOLDER = "npcs";

    public static final Pattern ENCOUNTER_HEADING = Pattern.compile("^#{1,6}\\s*Encounter:\\s*(.+?)\\s*$", Pattern.CASE_INSENSITIVE);
    public static final Pattern FOES_LINE = Pattern.compile("^\\s*foes:\\s*(.*)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern FOE_ENTRY = Pattern.compile("^\\s*(\\d+)\\s*x\\s*(.+?)\\s*\\(\\s*threat\\s+([\\d/.]+)\\s*\\)\\s*$", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANY_HEADING = Pattern.compile("^#{1,6}\\s");
    public static final Pattern MENTION = Pattern.compile("@([a-z][a-z0-9-]*)");

    private static final String[][] FOE_EMOJI = {
        { "rat", "🐀" }, { "turtle", "🐢" }, { "heron", "🪶" }, { "pike", "🐟" }, { "fish", "🐟" }, { "frog", "🐸" },
        { "toad", "🐸" }, { "snake", "🐍" }, { "fox", "🦊" }, { "cat", "🐈" }, { "crab", "🦀" }, { "goose", "🪿" },
        { "otter", "🦦" }, { "beaver", "🦫" }, { "mosquito", "🦟" }, { "croc", "🐊" }
    };

    private QuestModel() {
    }

    /** Splits text into lines the way editors count them ({@code \n} or {@code \r\n}). */
    public static String[] lines(String text) {
        return text.split("\\r?\\n", -1);
    }

    public static double parseThreat(String text) {
        try {
            if (text.contains("/")) {
                String[] parts = text.split("/", -1);
                double a = parts[0].isEmpty() ? 0 : Double.parseDouble(parts[0]);
                double b = parts.length < 2 || parts[1].isEmpty() ? 0 : Double.parseDouble(parts[1]);
                return b != 0 ? a / b : 0;
            }
            return Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static List<Foe> parseFoes(String text) {
        List<Foe> foes = new ArrayList<>();
        for (String entry : text.split(",", -1)) {
            Matcher m = FOE_ENTRY.matcher(entry.trim());
            if (!entry.isBlank() && m.matches()) {
                foes.add(new Foe(Integer.parseInt(m.group(1)), m.group(2), parseThreat(m.group(3)), m.group(3)));
            }
        }
        return foes;
    }

    public static List<Encounter> parseEncounters(String text) {
        List<Encounter> encounters = new ArrayList<>();
        String[] lines = lines(text);
        String name = null;
        int headingLine = -1;
        int foesLine = -1;
        List<Foe> foes = null;
        for (int index = 0; index < lines.length; index++) {
            String line = lines[index];
            Matcher heading = ENCOUNTER_HEADING.matcher(line);
            if (heading.matches()) {
                if (name != null) {
                    encounters.add(new Encounter(name, headingLine, foesLine, List.copyOf(foes)));
                }
                name = heading.group(1);
                headingLine = index;
                foesLine = -1;
                foes = new ArrayList<>();
                continue;
            }
            if (ANY_HEADING.matcher(line).find()) {
                if (name != null) {
                    encounters.add(new Encounter(name, headingLine, foesLine, List.copyOf(foes)));
                }
                name = null;
                continue;
            }
            Matcher foesMatch = FOES_LINE.matcher(line);
            if (name != null && foesMatch.matches()) {
                foesLine = index;
                foes.addAll(parseFoes(foesMatch.group(1)));
            }
        }
        if (name != null) {
            encounters.add(new Encounter(name, headingLine, foesLine, List.copyOf(foes)));
        }
        return encounters;
    }

    public static List<NpcMention> findMentions(String text) {
        List<NpcMention> result = new ArrayList<>();
        String[] lines = lines(text);
        for (int index = 0; index < lines.length; index++) {
            Matcher m = MENTION.matcher(lines[index]);
            while (m.find()) {
                result.add(new NpcMention(m.group(1), index, m.start(), m.end()));
            }
        }
        return result;
    }

    /**
     * Quest Forge's own (very scientific) balance formula: the summed threat of all foes against the party's
     * power, which is the sum of the ducks' levels.
     */
    public static EncounterAssessment assessEncounter(Encounter encounter, List<DuckSheet> party) {
        double threat = encounter.foes().stream().mapToDouble(foe -> foe.count() * foe.threat()).sum();
        int partyPower = party.stream().mapToInt(duck -> Math.max(1, duck.level)).sum();
        if (partyPower == 0) {
            partyPower = 1;
        }
        double ratio = threat / partyPower;
        Difficulty difficulty = ratio < 0.4 ? Difficulty.TRIVIAL
                : ratio < 0.8 ? Difficulty.FAIR : ratio < 1.2 ? Difficulty.HARD : Difficulty.DEADLY;
        return new EncounterAssessment(difficulty, Math.round(threat * 100) / 100.0, partyPower, ratio);
    }

    public static String foeEmoji(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (String[] entry : FOE_EMOJI) {
            if (n.contains(entry[0])) {
                return entry[1];
            }
        }
        return "👹";
    }

    public static String slugToName(String slug) {
        StringBuilder name = new StringBuilder();
        for (String part : slug.split("-")) {
            if (!name.isEmpty()) {
                name.append(' ');
            }
            if (!part.isEmpty()) {
                name.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return name.toString();
    }

    /** Formats a number without a trailing {@code .0}, the way JavaScript prints it: 3, 2.5, 0.25. */
    public static String formatNumber(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
