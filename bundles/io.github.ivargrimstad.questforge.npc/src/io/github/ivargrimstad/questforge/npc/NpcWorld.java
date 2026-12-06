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

import java.util.List;
import java.util.Optional;

import io.github.ivargrimstad.questforge.core.DiceRoll;
import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.ui.campaign.NpcDossier;

/** What the NPC tools can see and do in the campaign. */
public interface NpcWorld {

    List<NpcDossier> npcs();

    Optional<NpcDossier> findNpc(String slugOrName);

    List<DuckSheet> party();

    /** Rolls the dice where the table can see it, in the Dice Log. */
    Optional<DiceRoll> roll(String notation, String who);
}
