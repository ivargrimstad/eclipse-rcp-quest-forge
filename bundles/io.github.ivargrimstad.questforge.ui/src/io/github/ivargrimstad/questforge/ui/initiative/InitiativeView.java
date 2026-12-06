/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.initiative;

import java.util.List;

import org.eclipse.core.commands.common.CommandException;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.resource.FontDescriptor;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.resource.LocalResourceManager;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.handlers.IHandlerService;
import org.eclipse.ui.part.ViewPart;

import io.github.ivargrimstad.questforge.ui.HpBar;
import io.github.ivargrimstad.questforge.ui.PondColors;
import io.github.ivargrimstad.questforge.ui.QuestForgeCommands;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.initiative.InitiativeTracker.Combatant;
import io.github.ivargrimstad.questforge.ui.initiative.InitiativeTracker.Kind;

/** The initiative tracker view: who acts when, and how many feathers they have left. */
public class InitiativeView extends ViewPart {

    public static final String ID = "io.github.ivargrimstad.questforge.ui.initiative";

    private final InitiativeTracker tracker = QuestForgeUI.getDefault().tracker();
    private final Runnable listener = this::scheduleRefresh;
    private LocalResourceManager resources;
    private Font boldFont;
    private Font titleFont;
    private Font emojiFont;
    private Font bigEmojiFont;

    private Composite root;
    private Label title;
    private Label round;
    private Button rollButton;
    private Button nextButton;
    private Button clearButton;
    private ScrolledComposite scroller;
    private Composite list;

    /** Opens the view; without {@code activate} it doesn't take the focus. */
    public static void open(boolean activate) {
        IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
        if (window == null || window.getActivePage() == null) {
            return;
        }
        try {
            window.getActivePage().showView(ID, null, activate ? IWorkbenchPage.VIEW_ACTIVATE : IWorkbenchPage.VIEW_VISIBLE);
        } catch (PartInitException e) {
            QuestForgeUI.log("Could not open the initiative tracker", e);
        }
    }

    @Override
    public void createPartControl(Composite parent) {
        resources = new LocalResourceManager(JFaceResources.getResources(), parent);
        Font base = JFaceResources.getDefaultFont();
        boldFont = resources.create(FontDescriptor.createFrom(base).setStyle(SWT.BOLD));
        titleFont = resources.create(FontDescriptor.createFrom(base).setStyle(SWT.BOLD).increaseHeight(2));
        emojiFont = resources.create(FontDescriptor.createFrom(base).increaseHeight(6));
        bigEmojiFont = resources.create(FontDescriptor.createFrom(base).increaseHeight(30));

        root = new Composite(parent, SWT.NONE);
        PondColors.style(root, "qf-initiative", PondColors.FOAM, PondColors.DEEP);
        GridLayoutFactory.fillDefaults().margins(8, 8).spacing(6, 8).applyTo(root);

        Composite header = new Composite(root, SWT.NONE);
        PondColors.style(header, "qf-initiative", null, PondColors.DEEP);
        GridLayoutFactory.fillDefaults().numColumns(2).applyTo(header);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(header);
        title = PondColors.style(new Label(header, SWT.NONE), "qf-accent", PondColors.DUCK, PondColors.DEEP);
        title.setFont(titleFont);
        GridDataFactory.fillDefaults().grab(true, false).align(SWT.FILL, SWT.CENTER).applyTo(title);
        round = PondColors.style(new Label(header, SWT.CENTER), "qf-round", new Color(0x1a, 0x12, 0x05), PondColors.BEAK);
        round.setFont(boldFont);
        GridDataFactory.fillDefaults().align(SWT.END, SWT.CENTER).hint(80, SWT.DEFAULT).applyTo(round);

        Composite actions = new Composite(root, SWT.NONE);
        PondColors.style(actions, "qf-initiative", null, PondColors.DEEP);
        GridLayoutFactory.fillDefaults().numColumns(4).equalWidth(true).spacing(4, 4).applyTo(actions);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(actions);
        button(actions, "👥 Add party", QuestForgeCommands.ADD_PARTY);
        rollButton = button(actions, "🎲 Roll", QuestForgeCommands.ROLL_INITIATIVE);
        nextButton = button(actions, "⏭ Next turn", QuestForgeCommands.NEXT_TURN);
        clearButton = button(actions, "🧹 Clear", QuestForgeCommands.CLEAR_INITIATIVE);

        scroller = new ScrolledComposite(root, SWT.V_SCROLL);
        PondColors.style(scroller, "qf-initiative", null, PondColors.DEEP);
        scroller.setExpandHorizontal(true);
        scroller.setExpandVertical(true);
        GridDataFactory.fillDefaults().grab(true, true).applyTo(scroller);
        list = new Composite(scroller, SWT.NONE);
        PondColors.style(list, "qf-initiative", null, PondColors.DEEP);
        GridLayoutFactory.fillDefaults().spacing(0, 4).applyTo(list);
        scroller.setContent(list);
        scroller.addListener(SWT.Resize, e -> updateScrollSize());

        tracker.addListener(listener);
        refresh();
    }

    private Button button(Composite parent, String label, String commandId) {
        Button button = new Button(parent, SWT.PUSH);
        button.setText(label);
        button.setToolTipText(label.substring(label.indexOf(' ') + 1));
        GridDataFactory.fillDefaults().grab(true, false).applyTo(button);
        button.addListener(SWT.Selection, e -> execute(commandId));
        return button;
    }

    private static void execute(String commandId) {
        try {
            PlatformUI.getWorkbench().getService(IHandlerService.class).executeCommand(commandId, null);
        } catch (CommandException e) {
            QuestForgeUI.log("Could not run " + commandId, e);
        }
    }

    private void scheduleRefresh() {
        if (root != null && !root.isDisposed()) {
            root.getDisplay().asyncExec(this::refresh);
        }
    }

    private void refresh() {
        if (root == null || root.isDisposed()) {
            return;
        }
        List<Combatant> combatants = tracker.combatants();
        title.setText(tracker.encounterName() != null ? tracker.encounterName() : "No battle yet");
        title.setToolTipText(title.getText());
        round.setText(tracker.round() > 0 ? "Round " + tracker.round() : "");
        round.setVisible(tracker.round() > 0);
        boolean empty = combatants.isEmpty();
        rollButton.setEnabled(!empty);
        nextButton.setEnabled(!empty);
        clearButton.setEnabled(!empty);

        for (Control child : list.getChildren()) {
            child.dispose();
        }
        if (empty) {
            renderEmpty();
        } else {
            for (int index = 0; index < combatants.size(); index++) {
                renderCombatant(combatants.get(index), tracker.round() > 0 && index == tracker.turn());
            }
        }
        root.layout(true, true);
        updateScrollSize();
        setContentDescription("");
    }

    private void renderEmpty() {
        Composite empty = new Composite(list, SWT.NONE);
        PondColors.style(empty, "qf-initiative", null, PondColors.DEEP);
        GridLayoutFactory.fillDefaults().margins(12, 24).spacing(0, 8).applyTo(empty);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(empty);
        Label duck = PondColors.style(new Label(empty, SWT.CENTER), "qf-initiative", null, PondColors.DEEP);
        duck.setText("🦆");
        duck.setFont(bigEmojiFont);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(duck);
        Label calm = PondColors.style(new Label(empty, SWT.CENTER), "qf-muted", PondColors.MIST, PondColors.DEEP);
        calm.setText("The pond is calm.");
        GridDataFactory.fillDefaults().grab(true, false).applyTo(calm);
        Label hint = PondColors.style(new Label(empty, SWT.CENTER | SWT.WRAP), "qf-muted", PondColors.MIST, PondColors.DEEP);
        hint.setText("Click ⚔️ Start encounter above an encounter in a .quest file, or add the party.");
        GridDataFactory.fillDefaults().grab(true, false).hint(200, SWT.DEFAULT).applyTo(hint);
    }

    private void renderCombatant(Combatant c, boolean active) {
        boolean out = c.isOut();
        Color background = active ? PondColors.REEDS : PondColors.SHALLOWS;
        String rowClass = active ? "qf-row-active" : out ? "qf-row qf-row-out" : "qf-row";
        Color text = out ? PondColors.FADED : PondColors.FOAM;

        Composite row = PondColors.style(new Composite(list, SWT.NONE), rowClass, text, background);
        GridLayoutFactory.fillDefaults().numColumns(4).margins(0, 4).spacing(8, 2).applyTo(row);
        GridDataFactory.fillDefaults().grab(true, false).indent(active ? 4 : 0, 0).applyTo(row);

        Canvas strip = PondColors.style(new Canvas(row, SWT.NONE), rowClass, null, background);
        Color stripColor = c.kind() == Kind.DUCK ? PondColors.DUCK : PondColors.DANGER;
        strip.addPaintListener(e -> {
            e.gc.setBackground(stripColor);
            e.gc.fillRectangle(strip.getClientArea());
        });
        GridDataFactory.fillDefaults().span(1, 1).hint(3, SWT.DEFAULT).grab(false, true).applyTo(strip);

        Label init = PondColors.style(new Label(row, SWT.CENTER), "qf-beak", PondColors.BEAK, background);
        init.setText(c.initiative() == null ? "–" : String.valueOf(c.initiative()));
        init.setToolTipText("Initiative");
        init.setFont(boldFont);
        GridDataFactory.fillDefaults().align(SWT.CENTER, SWT.CENTER).hint(26, SWT.DEFAULT).applyTo(init);

        Label emoji = PondColors.style(new Label(row, SWT.CENTER), rowClass, text, background);
        emoji.setText(out ? (c.kind() == Kind.DUCK ? "😵" : "💥") : c.emoji());
        emoji.setFont(emojiFont);
        GridDataFactory.fillDefaults().align(SWT.CENTER, SWT.CENTER).applyTo(emoji);

        Composite body = PondColors.style(new Composite(row, SWT.NONE), rowClass, text, background);
        GridLayoutFactory.fillDefaults().margins(0, 0).spacing(2, 2).applyTo(body);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(body);

        Composite nameRow = PondColors.style(new Composite(body, SWT.NONE), rowClass, text, background);
        GridLayoutFactory.fillDefaults().numColumns(3).spacing(4, 0).applyTo(nameRow);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(nameRow);
        Label name = PondColors.style(new Label(nameRow, SWT.NONE), rowClass, text, background);
        name.setText(out ? c.name() + " (out)" : c.name());
        name.setToolTipText(c.name());
        name.setFont(boldFont);
        GridDataFactory.fillDefaults().grab(true, false).align(SWT.FILL, SWT.CENTER).applyTo(name);
        Label badge = PondColors.style(new Label(nameRow, SWT.CENTER), "qf-badge", PondColors.DUCK_INK, PondColors.DUCK);
        badge.setText(" TURN ");
        badge.setVisible(active);
        GridDataFactory.fillDefaults().align(SWT.END, SWT.CENTER).exclude(!active).applyTo(badge);
        Button remove = new Button(nameRow, SWT.PUSH | SWT.FLAT);
        remove.setText("✕");
        remove.setToolTipText("Remove " + c.name());
        remove.addListener(SWT.Selection, e -> tracker.remove(c.id()));
        GridDataFactory.fillDefaults().align(SWT.END, SWT.CENTER).applyTo(remove);

        Composite hpRow = PondColors.style(new Composite(body, SWT.NONE), rowClass, text, background);
        GridLayoutFactory.fillDefaults().numColumns(4).spacing(4, 0).applyTo(hpRow);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(hpRow);
        Button minus = new Button(hpRow, SWT.PUSH | SWT.FLAT);
        minus.setText("−");
        minus.setToolTipText("Damage (Shift: 5)");
        minus.addListener(SWT.Selection, e -> tracker.adjustHp(c.id(), (e.stateMask & SWT.SHIFT) != 0 ? -5 : -1));
        HpBar bar = PondColors.style(new HpBar(hpRow), rowClass, null, background);
        bar.setValue(c.hp(), c.maxHp());
        GridDataFactory.fillDefaults().grab(true, false).align(SWT.FILL, SWT.CENTER).applyTo(bar);
        Button plus = new Button(hpRow, SWT.PUSH | SWT.FLAT);
        plus.setText("+");
        plus.setToolTipText("Heal (Shift: 5)");
        plus.addListener(SWT.Selection, e -> tracker.adjustHp(c.id(), (e.stateMask & SWT.SHIFT) != 0 ? 5 : 1));
        Label hp = PondColors.style(new Label(hpRow, SWT.RIGHT), "qf-muted", PondColors.MIST, background);
        hp.setText(c.hp() + "/" + c.maxHp());
        GridDataFactory.fillDefaults().align(SWT.END, SWT.CENTER).hint(48, SWT.DEFAULT).applyTo(hp);
    }

    private void updateScrollSize() {
        if (list.isDisposed()) {
            return;
        }
        int width = scroller.getClientArea().width;
        scroller.setMinSize(list.computeSize(width, SWT.DEFAULT));
    }

    @Override
    public void setFocus() {
        if (nextButton != null && !nextButton.isDisposed()) {
            nextButton.setFocus();
        }
    }

    @Override
    public void dispose() {
        tracker.removeListener(listener);
        super.dispose();
    }
}
