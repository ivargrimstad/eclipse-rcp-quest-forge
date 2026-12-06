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

import org.eclipse.jface.action.GroupMarker;
import org.eclipse.jface.action.ICoolBarManager;
import org.eclipse.jface.action.IMenuManager;
import org.eclipse.jface.action.IStatusLineManager;
import org.eclipse.jface.action.IToolBarManager;
import org.eclipse.jface.action.MenuManager;
import org.eclipse.jface.action.Separator;
import org.eclipse.jface.action.ToolBarContributionItem;
import org.eclipse.jface.action.ToolBarManager;
import org.eclipse.swt.SWT;
import org.eclipse.ui.IWorkbenchActionConstants;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.actions.ActionFactory;
import org.eclipse.ui.actions.ActionFactory.IWorkbenchAction;
import org.eclipse.ui.actions.ContributionItemFactory;
import org.eclipse.ui.application.ActionBarAdvisor;
import org.eclipse.ui.application.IActionBarConfigurer;
import org.eclipse.ui.texteditor.ITextEditorActionConstants;

import io.github.ivargrimstad.questforge.ui.QuestForgeCommands;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.initiative.InitiativeTracker;

/**
 * Only the menus a game master needs: File, Edit, Quest, Window and Help. The Quest menu itself comes from
 * {@code plugin.xml}, so that the NPC bundle can add to it.
 */
public class QuestForgeActionBarAdvisor extends ActionBarAdvisor {

    private IWorkbenchAction save;
    private IWorkbenchAction saveAll;
    private IWorkbenchAction close;
    private IWorkbenchAction closeAll;
    private IWorkbenchAction refresh;
    private IWorkbenchAction quit;
    private IWorkbenchAction undo;
    private IWorkbenchAction redo;
    private IWorkbenchAction cut;
    private IWorkbenchAction copy;
    private IWorkbenchAction paste;
    private IWorkbenchAction delete;
    private IWorkbenchAction selectAll;
    private IWorkbenchAction find;
    private IWorkbenchAction preferences;
    private IWorkbenchAction resetPerspective;
    private IWorkbenchAction about;
    private IWorkbenchAction nextEditor;
    private IWorkbenchAction previousEditor;

    private InitiativeTracker tracker;
    private final Runnable turnUpdater = QuestForgeActionBarAdvisor::updateTurn;

    public QuestForgeActionBarAdvisor(IActionBarConfigurer configurer) {
        super(configurer);
    }

    @Override
    protected void makeActions(IWorkbenchWindow window) {
        save = register(ActionFactory.SAVE.create(window));
        saveAll = register(ActionFactory.SAVE_ALL.create(window));
        close = register(ActionFactory.CLOSE.create(window));
        closeAll = register(ActionFactory.CLOSE_ALL.create(window));
        refresh = register(ActionFactory.REFRESH.create(window));
        quit = register(ActionFactory.QUIT.create(window));
        undo = register(ActionFactory.UNDO.create(window));
        redo = register(ActionFactory.REDO.create(window));
        cut = register(ActionFactory.CUT.create(window));
        copy = register(ActionFactory.COPY.create(window));
        paste = register(ActionFactory.PASTE.create(window));
        delete = register(ActionFactory.DELETE.create(window));
        selectAll = register(ActionFactory.SELECT_ALL.create(window));
        find = register(ActionFactory.FIND.create(window));
        preferences = register(ActionFactory.PREFERENCES.create(window));
        resetPerspective = register(ActionFactory.RESET_PERSPECTIVE.create(window));
        about = register(ActionFactory.ABOUT.create(window));
        nextEditor = register(ActionFactory.NEXT_EDITOR.create(window));
        previousEditor = register(ActionFactory.PREVIOUS_EDITOR.create(window));
    }

    private IWorkbenchAction register(IWorkbenchAction action) {
        super.register(action);
        return action;
    }

    @Override
    protected void fillMenuBar(IMenuManager menuBar) {
        IWorkbenchWindow window = getActionBarConfigurer().getWindowConfigurer().getWindow();

        MenuManager file = new MenuManager("&File", IWorkbenchActionConstants.M_FILE);
        MenuManager newMenu = new MenuManager("&New", "new");
        newMenu.add(ContributionItemFactory.NEW_WIZARD_SHORTLIST.create(window));
        file.add(newMenu);
        file.add(new Separator());
        file.add(save);
        file.add(saveAll);
        file.add(new Separator());
        file.add(close);
        file.add(closeAll);
        file.add(new Separator());
        file.add(refresh);
        file.add(new GroupMarker(IWorkbenchActionConstants.MB_ADDITIONS));
        file.add(new Separator());
        file.add(quit);
        menuBar.add(file);

        MenuManager edit = new MenuManager("&Edit", IWorkbenchActionConstants.M_EDIT);
        edit.add(undo);
        edit.add(redo);
        edit.add(new Separator());
        edit.add(cut);
        edit.add(copy);
        edit.add(paste);
        edit.add(delete);
        edit.add(new Separator());
        edit.add(selectAll);
        edit.add(new Separator());
        edit.add(find);
        // The groups that the text editors add their actions to
        edit.add(new GroupMarker(IWorkbenchActionConstants.FIND_EXT));
        edit.add(new Separator(ITextEditorActionConstants.GROUP_ASSIST));
        edit.add(new GroupMarker(ITextEditorActionConstants.GROUP_INFORMATION));
        edit.add(new GroupMarker(IWorkbenchActionConstants.MB_ADDITIONS));
        menuBar.add(edit);

        // The Quest menu goes here
        menuBar.add(new GroupMarker(IWorkbenchActionConstants.MB_ADDITIONS));

        MenuManager windowMenu = new MenuManager("&Window", IWorkbenchActionConstants.M_WINDOW);
        MenuManager showView = new MenuManager("Show &View", "showView");
        showView.add(ContributionItemFactory.VIEWS_SHORTLIST.create(window));
        windowMenu.add(showView);
        windowMenu.add(resetPerspective);
        windowMenu.add(new Separator());
        windowMenu.add(nextEditor);
        windowMenu.add(previousEditor);
        windowMenu.add(new Separator());
        windowMenu.add(preferences);
        menuBar.add(windowMenu);

        MenuManager help = new MenuManager("&Help", IWorkbenchActionConstants.M_HELP);
        help.add(new GroupMarker(IWorkbenchActionConstants.MB_ADDITIONS));
        help.add(about);
        menuBar.add(help);
    }

    @Override
    protected void fillCoolBar(ICoolBarManager coolBar) {
        IToolBarManager files = new ToolBarManager(SWT.FLAT | SWT.RIGHT);
        files.add(save);
        coolBar.add(new ToolBarContributionItem(files, "io.github.ivargrimstad.questforge.toolbar.file"));
        // The Quest commands are added to the main toolbar from plugin.xml
        coolBar.add(new GroupMarker(IWorkbenchActionConstants.MB_ADDITIONS));
    }

    @Override
    protected void fillStatusLine(IStatusLineManager statusLine) {
        QuestForgeUI ui = QuestForgeUI.getDefault();
        statusLine.add(ui.statusItems().turn().createContribution());
        statusLine.add(ui.statusItems().lastRoll().createContribution());
        tracker = ui.tracker();
        tracker.addListener(turnUpdater);
        updateTurn();
    }

    /** Shows whose turn it is in the status bar; clicking it moves on to the next turn. */
    private static void updateTurn() {
        QuestForgeUI ui = QuestForgeUI.getDefault();
        InitiativeTracker tracker = ui.tracker();
        InitiativeTracker.Combatant active = tracker.active();
        if (active == null) {
            ui.statusItems().turn().clear();
            return;
        }
        String text = "📋 Round " + tracker.round() + " · " + active.emoji() + " " + active.name() + "'s turn";
        ui.statusItems().turn().set(text, "Next turn (" + keyFor(QuestForgeCommands.NEXT_TURN) + ")",
                QuestForgeCommands.NEXT_TURN);
    }

    private static String keyFor(String commandId) {
        var bindings = org.eclipse.ui.PlatformUI.getWorkbench().getService(org.eclipse.ui.keys.IBindingService.class);
        String key = bindings == null ? null : bindings.getBestActiveBindingFormattedFor(commandId);
        return key == null ? "no key" : key;
    }

    @Override
    public void dispose() {
        if (tracker != null) {
            tracker.removeListener(turnUpdater);
        }
        super.dispose();
    }
}
