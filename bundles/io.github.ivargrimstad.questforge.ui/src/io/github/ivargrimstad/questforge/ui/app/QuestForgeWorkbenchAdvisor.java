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

import java.net.URL;
import java.util.Optional;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.application.IWorkbenchConfigurer;
import org.eclipse.ui.application.IWorkbenchWindowConfigurer;
import org.eclipse.ui.application.WorkbenchAdvisor;
import org.eclipse.ui.application.WorkbenchWindowAdvisor;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.internal.ide.IDEInternalWorkbenchImages;
import org.eclipse.ui.internal.ide.IDEWorkbenchPlugin;
import org.osgi.framework.Bundle;
import org.osgi.service.prefs.BackingStoreException;

import io.github.ivargrimstad.questforge.ui.QuestForgeUI;

/** Sets up the workbench: the campaign, the Quest Forge perspective and the services that run in the background. */
@SuppressWarnings("restriction")
public class QuestForgeWorkbenchAdvisor extends WorkbenchAdvisor {

    private static final String WELCOMED = "welcomed";
    private static final String FIRST_SESSION = "sessions/01-the-great-breadcrumb-heist.quest";
    private static final String README = "README.quest";

    @Override
    public void initialize(IWorkbenchConfigurer configurer) {
        super.initialize(configurer);
        configurer.setSaveAndRestore(true);
        IDE.registerAdapters();
        declareIdeImages(configurer);
    }

    @Override
    public String getInitialWindowPerspectiveId() {
        return QuestForgePerspective.ID;
    }

    @Override
    public IAdaptable getDefaultPageInput() {
        return ResourcesPlugin.getWorkspace().getRoot();
    }

    @Override
    public WorkbenchWindowAdvisor createWorkbenchWindowAdvisor(IWorkbenchWindowConfigurer configurer) {
        return new QuestForgeWindowAdvisor(configurer);
    }

    @Override
    public void preStartup() {
        CampaignSetup.ensureCampaign();
    }

    @Override
    public void postStartup() {
        QuestForgeUI ui = QuestForgeUI.getDefault();
        ui.validator();
        openFirstSession();
    }

    /** On the very first start, opens the first session of the sample campaign, like the Theia app does. */
    private void openFirstSession() {
        IEclipsePreferences preferences = InstanceScope.INSTANCE.getNode(QuestForgeUI.PLUGIN_ID);
        if (preferences.getBoolean(WELCOMED, false)) {
            return;
        }
        IWorkbenchWindow window = getWorkbenchConfigurer().getWorkbench().getActiveWorkbenchWindow();
        IWorkbenchPage page = window == null ? null : window.getActivePage();
        Optional<IProject> campaign = QuestForgeUI.getDefault().campaign().root();
        if (page == null || campaign.isEmpty()) {
            return;
        }
        IFile file = campaign.get().getFile(FIRST_SESSION);
        if (!file.exists()) {
            file = campaign.get().getFile(README);
        }
        if (file.exists()) {
            try {
                IDE.openEditor(page, file, true);
            } catch (PartInitException e) {
                QuestForgeUI.log("Could not open " + file.getName(), e);
            }
        }
        preferences.putBoolean(WELCOMED, true);
        try {
            preferences.flush();
        } catch (BackingStoreException e) {
            QuestForgeUI.log("Could not save the preferences", e);
        }
    }

    @Override
    public void postShutdown() {
        IWorkspace workspace = ResourcesPlugin.getWorkspace();
        try {
            workspace.save(true, new NullProgressMonitor());
        } catch (CoreException e) {
            QuestForgeUI.log("Could not save the workspace state", e);
        }
    }

    /**
     * The Project Explorer and the Problems view expect the images that the Eclipse IDE application declares. An RCP
     * application has to declare them itself.
     */
    private static void declareIdeImages(IWorkbenchConfigurer configurer) {
        Bundle ide = Platform.getBundle(IDEWorkbenchPlugin.IDE_WORKBENCH);
        String obj = "$nl$/icons/full/obj16/";
        String etool = "$nl$/icons/full/etool16/";
        String eview = "$nl$/icons/full/eview16/";
        String elcl = "$nl$/icons/full/elcl16/";
        declare(configurer, ide, IDE.SharedImages.IMG_OBJ_PROJECT, obj + "prj_obj.svg", true);
        declare(configurer, ide, IDE.SharedImages.IMG_OBJ_PROJECT_CLOSED, obj + "cprj_obj.svg", true);
        declare(configurer, ide, IDE.SharedImages.IMG_OPEN_MARKER, elcl + "gotoobj_tsk.svg", true);
        declare(configurer, ide, IDE.SharedImages.IMG_OBJS_TASK_TSK, obj + "taskmrk_tsk.svg", true);
        declare(configurer, ide, IDE.SharedImages.IMG_OBJS_BKMRK_TSK, obj + "bkmrk_tsk.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_OBJS_ERROR_PATH, obj + "error_tsk.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_OBJS_WARNING_PATH, obj + "warn_tsk.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_OBJS_INFO_PATH, obj + "info_tsk.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_OBJS_FIXABLE_ERROR, obj + "quickfix_error_obj.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_OBJS_FIXABLE_WARNING, obj + "quickfix_warning_obj.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_OBJS_FIXABLE_INFO, obj + "quickfix_info_obj.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_OBJS_COMPLETE_TSK, obj + "complete_tsk.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_OBJS_INCOMPLETE_TSK, obj + "incomplete_tsk.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_ETOOL_PROBLEM_CATEGORY, etool + "problem_category.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_ETOOL_PROBLEMS_VIEW, eview + "problems_view.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_ETOOL_PROBLEMS_VIEW_ERROR, eview + "problems_view_error.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_ETOOL_PROBLEMS_VIEW_WARNING, eview + "problems_view_warning.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_ETOOL_PROBLEMS_VIEW_INFO, eview + "problems_view_info.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_LCL_FLAT_LAYOUT, elcl + "flatLayout.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_LCL_HIERARCHICAL_LAYOUT, elcl + "hierarchicalLayout.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_ETOOL_NEXT_NAV, etool + "next_nav.svg", true);
        declare(configurer, ide, IDEInternalWorkbenchImages.IMG_ETOOL_PREVIOUS_NAV, etool + "prev_nav.svg", true);
    }

    private static void declare(IWorkbenchConfigurer configurer, Bundle bundle, String key, String path, boolean shared) {
        if (bundle != null) {
            URL url = FileLocator.find(bundle, IPath.fromOSString(path));
            if (url != null) {
                configurer.declareImage(key, ImageDescriptor.createFromURL(url), shared);
            }
        }
    }
}
