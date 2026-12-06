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

/** The six duck abilities and the classic ability each one stands for. */
public enum Ability {
    BEAK("beak", "Beak", "Strength: pecking, pulling, prying open bread bins"),
    WADDLE("waddle", "Waddle", "Dexterity: sneaking, dodging, balancing on lily pads"),
    DOWN("down", "Down", "Constitution: fluffiness, stamina, cold-water resistance"),
    WITS("wits", "Wits", "Intelligence: lore, riddles, reading the pond map"),
    INSTINCT("instinct", "Instinct", "Wisdom: noticing herons, sensing danger"),
    QUACK("quack", "Quack", "Charisma: persuasion, intimidation, a well-timed honk");

    private final String key;
    private final String label;
    private final String hint;

    Ability(String key, String label, String hint) {
        this.key = key;
        this.label = label;
        this.hint = hint;
    }

    /** The key in a duck sheet's {@code abilities} object. */
    public String key() {
        return key;
    }

    public String label() {
        return label;
    }

    public String hint() {
        return hint;
    }
}
