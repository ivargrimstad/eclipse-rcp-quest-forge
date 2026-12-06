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
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.campaign.NpcDossier;

/** The open campaign and the Dice Log. */
public final class CampaignWorld implements NpcWorld {

    @Override
    public List<NpcDossier> npcs() {
        return QuestForgeUI.getDefault().campaign().npcs();
    }

    @Override
    public Optional<NpcDossier> findNpc(String slugOrName) {
        return QuestForgeUI.getDefault().campaign().findNpc(slugOrName);
    }

    @Override
    public List<DuckSheet> party() {
        return QuestForgeUI.getDefault().campaign().partySheets();
    }

    @Override
    public Optional<DiceRoll> roll(String notation, String who) {
        return QuestForgeUI.getDefault().diceLog().roll(notation, who);
    }
}
