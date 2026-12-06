/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.dice;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.console.ConsolePlugin;
import org.eclipse.ui.console.IConsole;
import org.eclipse.ui.console.IConsoleConstants;
import org.eclipse.ui.console.IConsoleView;
import org.eclipse.ui.console.MessageConsole;
import org.eclipse.ui.console.MessageConsoleStream;

import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.core.DiceRoll;
import io.github.ivargrimstad.questforge.ui.PondColors;
import io.github.ivargrimstad.questforge.ui.QuestForgeCommands;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.app.StatusItems;

/**
 * Rolls dice and records every roll in the "Dice Log" console, and flashes the last roll in the status bar.
 * Safe to use from any thread, e.g. from the NPC agent.
 */
public final class DiceLog {

    public static final String CONSOLE_NAME = "Dice Log";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int FLASH_MILLIS = 8000;

    private final StatusItems statusItems;
    private MessageConsole console;
    private MessageConsoleStream info;
    private MessageConsoleStream warning;
    private final Runnable clearFlash;

    public DiceLog(StatusItems statusItems) {
        this.statusItems = statusItems;
        this.clearFlash = () -> statusItems.lastRoll().clear();
    }

    public Optional<DiceRoll> roll(String notation, String who) {
        Optional<DiceRoll> result = Dice.rollNotation(notation);
        result.ifPresent(r -> record(r, who));
        return result;
    }

    public void record(DiceRoll result, String who) {
        String prefix = who == null || who.isBlank() ? "" : who + ": ";
        String line = "[" + LocalTime.now().format(TIME) + "] 🎲 " + prefix + Dice.describe(result);
        if (result.fumble()) {
            stream(true).println(line);
        } else {
            stream(false).println(line);
        }
        show(false);
        flash(result, who);
    }

    /** Writes a free-text line, e.g. an initiative summary. */
    public void note(String text) {
        stream(false).println(text);
        show(false);
    }

    /** Shows the Dice Log; without {@code activate} it doesn't take the focus from the editor. */
    public void show(boolean activate) {
        runInUi(() -> {
            IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
            if (window == null && PlatformUI.getWorkbench().getWorkbenchWindowCount() > 0) {
                window = PlatformUI.getWorkbench().getWorkbenchWindows()[0];
            }
            IWorkbenchPage page = window == null ? null : window.getActivePage();
            if (page == null) {
                return;
            }
            try {
                IConsoleView view = (IConsoleView) page.showView(IConsoleConstants.ID_CONSOLE_VIEW, null,
                        activate ? IWorkbenchPage.VIEW_ACTIVATE : IWorkbenchPage.VIEW_VISIBLE);
                view.display(console());
            } catch (PartInitException e) {
                QuestForgeUI.log("Could not show the Dice Log", e);
            }
        });
    }

    private void flash(DiceRoll result, String who) {
        String icon = result.critical() ? "⭐" : result.fumble() ? "🔥" : "🎲";
        String text = icon + " " + (who == null || who.isBlank() ? "" : who + " ") + result.expression().text() + " = "
                + result.total();
        statusItems.lastRoll().set(text, Dice.describe(result), QuestForgeCommands.SHOW_DICE_LOG);
        runInUi(() -> {
            Display display = Display.getCurrent();
            display.timerExec(-1, clearFlash);
            display.timerExec(FLASH_MILLIS, clearFlash);
        });
    }

    private synchronized MessageConsole console() {
        if (console == null) {
            console = new MessageConsole(CONSOLE_NAME, QuestForgeUI.image("icons/dice-log.svg"));
            info = console.newMessageStream();
            warning = console.newMessageStream();
            ConsolePlugin.getDefault().getConsoleManager().addConsoles(new IConsole[] { console });
            runInUi(() -> warning.setColor(PondColors.BEAK));
        }
        return console;
    }

    private synchronized MessageConsoleStream stream(boolean isWarning) {
        console();
        return isWarning ? warning : info;
    }

    private static void runInUi(Runnable runnable) {
        if (!PlatformUI.isWorkbenchRunning()) {
            return;
        }
        Display display = PlatformUI.getWorkbench().getDisplay();
        if (Display.getCurrent() == display) {
            runnable.run();
        } else if (!display.isDisposed()) {
            display.asyncExec(runnable);
        }
    }
}
