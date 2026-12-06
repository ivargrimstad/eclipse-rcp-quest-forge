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

import java.io.File;
import java.net.URL;

import org.eclipse.core.runtime.Platform;
import org.eclipse.equinox.app.IApplication;
import org.eclipse.equinox.app.IApplicationContext;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.osgi.service.datalocation.Location;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.PlatformUI;

/**
 * Starts Quest Forge. Its settings and workspace metadata live in {@code ~/.quest-forge}; the campaign itself is a
 * normal folder in {@code ~/Documents/Quest Forge}.
 */
public class QuestForgeApplication implements IApplication {

    /** Where Quest Forge keeps its settings, like the Theia app. */
    public static final File SETTINGS_DIR = new File(System.getProperty("user.home"), ".quest-forge");

    @Override
    public Object start(IApplicationContext context) throws Exception {
        Display.setAppName("Quest Forge");
        Display display = PlatformUI.createDisplay();
        try {
            if (!lockWorkspace(display)) {
                return EXIT_OK;
            }
            int code = PlatformUI.createAndRunWorkbench(display, new QuestForgeWorkbenchAdvisor());
            return code == PlatformUI.RETURN_RESTART ? EXIT_RESTART : EXIT_OK;
        } finally {
            Location instance = Platform.getInstanceLocation();
            if (instance != null && instance.isLocked()) {
                instance.release();
            }
            display.dispose();
        }
    }

    private static boolean lockWorkspace(Display display) throws Exception {
        Location instance = Platform.getInstanceLocation();
        if (instance == null) {
            return true;
        }
        if (!instance.isSet()) {
            File workspace = new File(SETTINGS_DIR, "workspace");
            workspace.mkdirs();
            instance.set(new URL("file", null, workspace.getAbsolutePath() + File.separator), false);
        }
        if (instance.isLocked() || instance.lock()) {
            return true;
        }
        MessageDialog.openError(null, "Quest Forge",
                "Quest Forge is already running. Only one copy can keep the campaign at a time.");
        return false;
    }

    @Override
    public void stop() {
        if (!PlatformUI.isWorkbenchRunning()) {
            return;
        }
        IWorkbench workbench = PlatformUI.getWorkbench();
        Display display = workbench.getDisplay();
        display.syncExec(() -> {
            if (!display.isDisposed()) {
                workbench.close();
            }
        });
    }
}
