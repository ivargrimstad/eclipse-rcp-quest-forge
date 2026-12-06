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

/** How dangerous an encounter is for the party. */
public enum Difficulty {
    TRIVIAL("🪶"), FAIR("⚖️"), HARD("🔥"), DEADLY("☠️");

    private final String icon;

    Difficulty(String icon) {
        this.icon = icon;
    }

    public String icon() {
        return icon;
    }

    /** The lower-case name, e.g. {@code deadly}. */
    public String label() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
