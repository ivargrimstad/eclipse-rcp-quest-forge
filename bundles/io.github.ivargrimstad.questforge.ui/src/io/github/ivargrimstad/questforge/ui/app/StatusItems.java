/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.app;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.commands.common.CommandException;
import org.eclipse.jface.action.ContributionItem;
import org.eclipse.jface.action.IContributionManager;
import org.eclipse.jface.action.StatusLineLayoutData;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CLabel;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.IHandlerService;

import io.github.ivargrimstad.questforge.ui.PondColors;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;

/**
 * The Quest Forge items in the status bar: whose turn it is and the last roll. Each item runs a command when
 * clicked, like the status bar items of the Theia app.
 */
public final class StatusItems {

    public static final String TURN_ID = "io.github.ivargrimstad.questforge.status.turn";
    public static final String LAST_ROLL_ID = "io.github.ivargrimstad.questforge.status.lastRoll";

    private final Item turn = new Item(TURN_ID);
    private final Item lastRoll = new Item(LAST_ROLL_ID);

    public Item turn() {
        return turn;
    }

    public Item lastRoll() {
        return lastRoll;
    }

    /** A clickable status bar item. Each workbench window gets its own copy of the label. */
    public static final class Item {

        private final String id;
        private final List<Contribution> contributions = new ArrayList<>();
        private String text = "";
        private String tooltip = "";
        private String commandId;

        Item(String id) {
            this.id = id;
        }

        /** Creates the contribution for one window's status line. */
        public ContributionItem createContribution() {
            Contribution contribution = new Contribution(id, this);
            contributions.add(contribution);
            return contribution;
        }

        /** Shows the item; an empty text hides it. Safe to call from any thread. */
        public void set(String text, String tooltip, String commandId) {
            Display display = PlatformUI.isWorkbenchRunning() ? PlatformUI.getWorkbench().getDisplay() : null;
            if (display == null || display.isDisposed()) {
                return;
            }
            display.asyncExec(() -> {
                this.text = text == null ? "" : text;
                this.tooltip = tooltip == null ? "" : tooltip;
                this.commandId = commandId;
                for (Contribution contribution : List.copyOf(contributions)) {
                    contribution.refresh();
                }
            });
        }

        public void clear() {
            set("", "", null);
        }

        void remove(Contribution contribution) {
            contributions.remove(contribution);
        }
    }

    private static final class Contribution extends ContributionItem {

        private final Item item;

        Contribution(String id, Item item) {
            super(id);
            this.item = item;
        }

        @Override
        public void fill(Composite parent) {
            Label separator = new Label(parent, SWT.SEPARATOR);
            StatusLineLayoutData separatorData = new StatusLineLayoutData();
            separatorData.heightHint = 16;
            separator.setLayoutData(separatorData);
            CLabel label = new CLabel(parent, SWT.SHADOW_NONE);
            PondColors.style(label, "qf-status", PondColors.DUCK_INK, null);
            label.setText(item.text);
            label.setToolTipText(item.tooltip);
            StatusLineLayoutData data = new StatusLineLayoutData();
            GC gc = new GC(label);
            try {
                data.widthHint = gc.textExtent(item.text).x + 16;
            } finally {
                gc.dispose();
            }
            label.setLayoutData(data);
            label.addListener(SWT.MouseUp, event -> runCommand());
            label.setCursor(parent.getDisplay().getSystemCursor(SWT.CURSOR_HAND));
        }

        @Override
        public boolean isVisible() {
            return !item.text.isEmpty();
        }

        @Override
        public boolean isDynamic() {
            return true;
        }

        /** Rebuilds the status line, which fills this item again with the current text, or leaves it out. */
        void refresh() {
            IContributionManager parent = getParent();
            if (parent != null) {
                parent.markDirty();
                parent.update(true);
            }
        }

        @Override
        public void dispose() {
            item.remove(this);
            super.dispose();
        }

        private void runCommand() {
            if (item.commandId == null) {
                return;
            }
            try {
                PlatformUI.getWorkbench().getService(IHandlerService.class).executeCommand(item.commandId, null);
            } catch (CommandException e) {
                QuestForgeUI.log("Could not run " + item.commandId, e);
            }
        }
    }
}
