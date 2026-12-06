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

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.jface.dialogs.InputDialog;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.handlers.HandlerUtil;

import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.ui.initiative.InitiativeTracker;
import io.github.ivargrimstad.questforge.ui.initiative.InitiativeView;

/** Runs the Quest menu commands: rolling dice and driving the initiative tracker. */
public class QuestForgeHandler extends AbstractHandler {

    private static String lastNotation = "d20";

    @Override
    public Object execute(ExecutionEvent event) {
        QuestForgeUI ui = QuestForgeUI.getDefault();
        InitiativeTracker tracker = ui.tracker();
        switch (event.getCommand().getId()) {
            case QuestForgeCommands.ROLL -> roll(HandlerUtil.getActiveShell(event));
            case QuestForgeCommands.SHOW_DICE_LOG -> ui.diceLog().show(true);
            case QuestForgeCommands.SHOW_INITIATIVE -> InitiativeView.open(true);
            case QuestForgeCommands.ADD_PARTY -> {
                tracker.addParty(ui.campaign().partySheets());
                InitiativeView.open(true);
            }
            case QuestForgeCommands.ROLL_INITIATIVE -> tracker.rollInitiative();
            case QuestForgeCommands.NEXT_TURN -> tracker.nextTurn();
            case QuestForgeCommands.CLEAR_INITIATIVE -> tracker.clear();
            default -> throw new IllegalArgumentException(event.getCommand().getId());
        }
        return null;
    }

    private static void roll(Shell shell) {
        InputDialog dialog = new InputDialog(shell, "🎲 Roll Dice",
                "Dice notation, e.g. d20+3, 2d6, 4d8-1, d% or 3dQ (Quack Die)", lastNotation,
                value -> Dice.parse(value).isPresent() ? null : "That is not dice notation. Try d20+2.");
        if (dialog.open() == Window.OK) {
            lastNotation = dialog.getValue().trim();
            QuestForgeUI.getDefault().diceLog().roll(lastNotation, null);
        }
    }
}
