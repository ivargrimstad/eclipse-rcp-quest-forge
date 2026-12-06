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

import org.eclipse.swt.graphics.Point;
import org.eclipse.ui.application.ActionBarAdvisor;
import org.eclipse.ui.application.IActionBarConfigurer;
import org.eclipse.ui.application.IWorkbenchWindowConfigurer;
import org.eclipse.ui.application.WorkbenchWindowAdvisor;

import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.campaign.CampaignService;

/** The main window: big enough for notes and the tracker, no perspective bar, titled after the campaign. */
public class QuestForgeWindowAdvisor extends WorkbenchWindowAdvisor {

    private final Runnable titleUpdater = this::updateTitle;

    public QuestForgeWindowAdvisor(IWorkbenchWindowConfigurer configurer) {
        super(configurer);
    }

    @Override
    public ActionBarAdvisor createActionBarAdvisor(IActionBarConfigurer configurer) {
        return new QuestForgeActionBarAdvisor(configurer);
    }

    @Override
    public void preWindowOpen() {
        IWorkbenchWindowConfigurer configurer = getWindowConfigurer();
        configurer.setInitialSize(new Point(1400, 900));
        configurer.setShowCoolBar(true);
        configurer.setShowStatusLine(true);
        configurer.setShowPerspectiveBar(false);
        configurer.setShowProgressIndicator(true);
        configurer.setTitle(title());
    }

    @Override
    public void postWindowOpen() {
        QuestForgeUI.getDefault().campaign().addListener(titleUpdater);
        updateTitle();
    }

    @Override
    public void dispose() {
        QuestForgeUI ui = QuestForgeUI.getDefault();
        if (ui != null) {
            ui.campaign().removeListener(titleUpdater);
        }
        super.dispose();
    }

    private void updateTitle() {
        var shell = getWindowConfigurer().getWindow().getShell();
        if (shell != null && !shell.isDisposed()) {
            shell.getDisplay().asyncExec(() -> {
                if (!shell.isDisposed()) {
                    getWindowConfigurer().setTitle(title());
                }
            });
        }
    }

    private static String title() {
        CampaignService campaign = QuestForgeUI.getDefault().campaign();
        return campaign.root().map(project -> "Quest Forge — " + project.getName()).orElse("Quest Forge");
    }
}
