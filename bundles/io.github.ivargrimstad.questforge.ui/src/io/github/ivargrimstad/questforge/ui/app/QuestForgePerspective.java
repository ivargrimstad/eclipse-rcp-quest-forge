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

import org.eclipse.ui.IFolderLayout;
import org.eclipse.ui.IPageLayout;
import org.eclipse.ui.IPerspectiveFactory;
import org.eclipse.ui.console.IConsoleConstants;

import io.github.ivargrimstad.questforge.ui.initiative.InitiativeView;

/**
 * The only perspective: the campaign on the left, the notes in the middle, the initiative tracker on the right,
 * and problems and the Dice Log below.
 */
public class QuestForgePerspective implements IPerspectiveFactory {

    public static final String ID = "io.github.ivargrimstad.questforge.ui.perspective";
    public static final String PROJECT_EXPLORER = "org.eclipse.ui.navigator.ProjectExplorer";
    public static final String RIGHT = "io.github.ivargrimstad.questforge.ui.right";
    public static final String BOTTOM = "io.github.ivargrimstad.questforge.ui.bottom";

    @Override
    public void createInitialLayout(IPageLayout layout) {
        String editors = layout.getEditorArea();
        layout.setEditorAreaVisible(true);

        IFolderLayout left = layout.createFolder("io.github.ivargrimstad.questforge.ui.left", IPageLayout.LEFT, 0.2f, editors);
        left.addView(PROJECT_EXPLORER);

        IFolderLayout right = layout.createFolder(RIGHT, IPageLayout.RIGHT, 0.72f, editors);
        right.addView(InitiativeView.ID);

        IFolderLayout bottom = layout.createFolder(BOTTOM, IPageLayout.BOTTOM, 0.72f, editors);
        bottom.addView(IPageLayout.ID_PROBLEM_VIEW);
        bottom.addView(IConsoleConstants.ID_CONSOLE_VIEW);

        layout.addShowViewShortcut(PROJECT_EXPLORER);
        layout.addShowViewShortcut(InitiativeView.ID);
        layout.addShowViewShortcut(IPageLayout.ID_PROBLEM_VIEW);
        layout.addShowViewShortcut(IConsoleConstants.ID_CONSOLE_VIEW);
        layout.addShowViewShortcut(IPageLayout.ID_OUTLINE);

        layout.addNewWizardShortcut("org.eclipse.ui.wizards.new.file");
        layout.addNewWizardShortcut("org.eclipse.ui.wizards.new.folder");
    }
}
