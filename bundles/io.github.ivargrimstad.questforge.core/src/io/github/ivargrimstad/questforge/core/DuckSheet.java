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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A duck's character sheet, as stored in a {@code party/*.duck.json} file. The field names and their order match
 * the JSON file, so the sheet can be read and written with a reflective JSON mapper.
 */
public class DuckSheet {

    public String name = "";
    public String portrait;
    public String species = "";
    public String calling = "";
    public int level = 1;
    public int hp;
    public int maxHp;
    public int initiativeBonus;
    public Map<String, Integer> abilities = new LinkedHashMap<>();
    public List<String> traits = new ArrayList<>();
    public List<String> inventory = new ArrayList<>();
    public String notes;

    /** The score of an ability; 10 if the sheet doesn't have it. */
    public int score(Ability ability) {
        Integer value = abilities == null ? null : abilities.get(ability.key());
        return value == null ? 10 : value;
    }

    public String portraitOrDefault() {
        return portrait == null || portrait.isBlank() ? "🦆" : portrait;
    }

    /** Fills in what a hand-written sheet may leave out, so the form editor can show every field. */
    public DuckSheet normalize() {
        name = name == null ? "" : name;
        species = species == null ? "" : species;
        calling = calling == null ? "" : calling;
        Map<String, Integer> complete = new LinkedHashMap<>();
        for (Ability ability : Ability.values()) {
            complete.put(ability.key(), score(ability));
        }
        if (abilities != null) {
            abilities.forEach(complete::putIfAbsent);
        }
        abilities = complete;
        traits = traits == null ? new ArrayList<>() : new ArrayList<>(traits);
        inventory = inventory == null ? new ArrayList<>() : new ArrayList<>(inventory);
        return this;
    }
}
