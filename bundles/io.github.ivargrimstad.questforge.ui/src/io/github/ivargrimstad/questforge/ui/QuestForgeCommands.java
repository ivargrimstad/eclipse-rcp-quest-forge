/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui;

/** The ids of the Quest Forge commands, as declared in plugin.xml. */
public final class QuestForgeCommands {

    public static final String ROLL = "io.github.ivargrimstad.questforge.roll";
    public static final String SHOW_DICE_LOG = "io.github.ivargrimstad.questforge.diceLog.show";
    public static final String SHOW_INITIATIVE = "io.github.ivargrimstad.questforge.initiative.show";
    public static final String ADD_PARTY = "io.github.ivargrimstad.questforge.initiative.addParty";
    public static final String ROLL_INITIATIVE = "io.github.ivargrimstad.questforge.initiative.roll";
    public static final String NEXT_TURN = "io.github.ivargrimstad.questforge.initiative.next";
    public static final String CLEAR_INITIATIVE = "io.github.ivargrimstad.questforge.initiative.clear";

    private QuestForgeCommands() {
    }
}
