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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import com.anthropic.core.JsonValue;
import com.anthropic.models.beta.messages.BetaTool;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import io.github.ivargrimstad.questforge.core.Ability;
import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.core.DiceRoll;
import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.ui.campaign.NpcDossier;

/**
 * The tools the NPC agent can call: list the NPCs, read a dossier, look up the party and roll dice. They only read
 * the campaign (or roll dice), so they never need the game master's confirmation.
 */
public final class NpcTools {

    public static final String LIST_NPCS = "questforge_listNpcs";
    public static final String GET_NPC = "questforge_getNpcDossier";
    public static final String GET_PARTY = "questforge_getParty";
    public static final String ROLL_DICE = "questforge_rollDice";

    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** A tool's answer; {@code error} results tell Claude its input was unusable. */
    public record Result(String content, boolean error) {
        static Result ok(String content) {
            return new Result(content, false);
        }
    }

    private final NpcWorld world;

    public NpcTools(NpcWorld world) {
        this.world = world;
    }

    /** The tool definitions. Requests are streamed, so the tool input streams too. */
    public static List<BetaTool> definitions() {
        return List.of(
                tool(LIST_NPCS, "Lists every NPC in the campaign with their slug, name and one-line tagline.",
                        Map.of(), List.of()),
                tool(GET_NPC, "Returns the full dossier of one NPC: personality, voice, what they want, what they know "
                        + "and their secrets.",
                        Map.of("npc", stringProperty("The NPC slug (e.g. \"madame-mallard\") or name")), List.of("npc")),
                tool(GET_PARTY, "Returns the player characters (the party of ducks): names, callings, levels, HP, "
                        + "ability modifiers and traits.", Map.of(), List.of()),
                tool(ROLL_DICE, "Rolls dice in standard notation (e.g. \"d20+3\", \"2d6\") for an NPC check. The roll is "
                        + "shown to the table in the Dice Log.",
                        orderedMap("notation", stringProperty("Dice notation, e.g. \"d20+2\""),
                                "who", stringProperty("Who rolls and for what, e.g. \"Grimble (Deception)\"")),
                        List.of("notation")));
    }

    private static Map<String, Object> stringProperty(String description) {
        return orderedMap("type", "string", "description", description);
    }

    private static <V> Map<String, V> orderedMap(String k1, V v1, String k2, V v2) {
        Map<String, V> map = new LinkedHashMap<>();
        map.put(k1, v1);
        map.put(k2, v2);
        return map;
    }

    private static BetaTool tool(String name, String description, Map<String, ?> properties, List<String> required) {
        BetaTool.InputSchema.Properties.Builder props = BetaTool.InputSchema.Properties.builder();
        properties.forEach((key, value) -> props.putAdditionalProperty(key, JsonValue.from(value)));
        return BetaTool.builder()
                .name(name)
                .description(description)
                .inputSchema(BetaTool.InputSchema.builder().properties(props.build()).required(required).build())
                .eagerInputStreaming(true)
                .build();
    }

    /**
     * Runs a tool. The input streams in unvalidated, so it is checked against the tool's schema first; a bad input
     * returns an {@code INVALID_JSON} error result instead of running the tool.
     *
     * @param input the parsed input, or {@code null} if it could not be parsed
     * @param rawInput the input as received, for the error result
     */
    public Result run(String name, Map<?, ?> input, String rawInput) {
        Optional<String> invalid = validate(name, input);
        if (invalid.isPresent()) {
            return new Result(JSON.toJson(orderedMap("INVALID_JSON", rawInput == null ? "" : rawInput,
                    "problem", invalid.get())), true);
        }
        return switch (name) {
            case LIST_NPCS -> Result.ok(json(world.npcs().stream().map(npc -> {
                Map<String, String> entry = new LinkedHashMap<>();
                entry.put("slug", npc.slug());
                entry.put("name", npc.name());
                entry.put("tagline", npc.tagline());
                return entry;
            }).toList()));
            case GET_NPC -> {
                String npc = (String) input.get("npc");
                yield Result.ok(world.findNpc(npc).map(NpcDossier::content)
                        .orElseGet(() -> "No NPC named \"" + npc + "\". Known NPCs: "
                                + world.npcs().stream().map(NpcDossier::slug).collect(Collectors.joining(", "))));
            }
            case GET_PARTY -> Result.ok(json(world.party().stream().map(NpcTools::partyEntry).toList()));
            case ROLL_DICE -> {
                String notation = (String) input.get("notation");
                String who = input.get("who") instanceof String s ? s : null;
                Optional<DiceRoll> result = world.roll(notation, who);
                yield Result.ok(result.map(r -> {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    entry.put("total", r.total());
                    entry.put("rolls", r.rolls());
                    entry.put("critical", r.critical());
                    entry.put("fumble", r.fumble());
                    return json(entry);
                }).orElse("\"" + notation + "\" is not valid dice notation."));
            }
            default -> new Result("Unknown tool: " + name, true);
        };
    }

    /** A short description of a call for the chat, e.g. "Grimble (Deception): d20+3". */
    public static String label(String name, Map<?, ?> input) {
        Object npc = input == null ? null : input.get("npc");
        Object notation = input == null ? null : input.get("notation");
        Object who = input == null ? null : input.get("who");
        return switch (name) {
            case LIST_NPCS -> "📇 Looking up the NPCs";
            case GET_NPC -> "📜 Reading the dossier of " + (npc == null ? "an NPC" : npc);
            case GET_PARTY -> "🦆 Looking at the party";
            case ROLL_DICE -> "🎲 Rolling " + (who instanceof String w && !w.isBlank() ? w + ": " : "")
                    + (notation == null ? "" : notation);
            default -> "🔧 " + name;
        };
    }

    private static Optional<String> validate(String name, Map<?, ?> input) {
        if (input == null) {
            return Optional.of("The input is not a JSON object.");
        }
        return switch (name) {
            case GET_NPC -> requireString(input, "npc");
            case ROLL_DICE -> requireString(input, "notation").or(() -> optionalString(input, "who"));
            default -> Optional.empty();
        };
    }

    private static Optional<String> requireString(Map<?, ?> input, String key) {
        return input.get(key) instanceof String value && !value.isBlank() ? Optional.empty()
                : Optional.of("\"" + key + "\" must be a non-empty string.");
    }

    private static Optional<String> optionalString(Map<?, ?> input, String key) {
        Object value = input.get(key);
        return value == null || value instanceof String ? Optional.empty()
                : Optional.of("\"" + key + "\" must be a string.");
    }

    private static Map<String, Object> partyEntry(DuckSheet sheet) {
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("name", sheet.name);
        entry.put("species", sheet.species);
        entry.put("calling", sheet.calling);
        entry.put("level", sheet.level);
        entry.put("hp", sheet.hp + "/" + sheet.maxHp);
        Map<String, String> abilities = new LinkedHashMap<>();
        for (Ability ability : Ability.values()) {
            abilities.put(ability.label(), Dice.formatModifier(Dice.modifierFor(sheet.score(ability))));
        }
        entry.put("abilities", abilities);
        entry.put("traits", sheet.traits);
        return entry;
    }

    private static String json(Object value) {
        return JSON.toJson(value);
    }
}
