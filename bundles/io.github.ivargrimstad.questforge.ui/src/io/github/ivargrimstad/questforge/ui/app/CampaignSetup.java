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
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.Platform;
import org.osgi.framework.Bundle;

import io.github.ivargrimstad.questforge.ui.QuestForgeUI;

/**
 * Makes sure there is a campaign to open. On first start the sample campaign, "The Great Breadcrumb Heist", is
 * copied to {@code ~/Documents/Quest Forge} and opened. The campaign folder stays a plain folder you can back up or
 * share; Eclipse only adds a small {@code .project} file to it.
 *
 * <p>Start Quest Forge with {@code -Dquestforge.campaign=/path} or set {@code QUEST_FORGE_CAMPAIGN} to open another
 * campaign folder.
 */
public final class CampaignSetup {

    public static final String CAMPAIGN_BUNDLE = "io.github.ivargrimstad.questforge.campaign";
    public static final String SAMPLE_NAME = "The Great Breadcrumb Heist";

    private CampaignSetup() {
    }

    public static void ensureCampaign() {
        try {
            IWorkspace workspace = ResourcesPlugin.getWorkspace();
            Path requested = requestedFolder();
            if (requested != null) {
                IProject campaign = open(workspace, requested);
                // Only one campaign is open at a time
                for (IProject other : workspace.getRoot().getProjects()) {
                    if (!other.equals(campaign) && other.isOpen()) {
                        other.close(new NullProgressMonitor());
                    }
                }
                return;
            }
            if (workspace.getRoot().getProjects().length > 0) {
                return;
            }
            Path sample = Path.of(System.getProperty("user.home"), "Documents", "Quest Forge", SAMPLE_NAME);
            if (!Files.exists(sample)) {
                seed(sample);
            }
            open(workspace, sample);
        } catch (IOException | CoreException e) {
            QuestForgeUI.log("Could not set up the campaign", e);
        }
    }

    private static Path requestedFolder() {
        String folder = System.getProperty("questforge.campaign");
        if (folder == null || folder.isBlank()) {
            folder = System.getenv("QUEST_FORGE_CAMPAIGN");
        }
        if (folder == null || folder.isBlank()) {
            return null;
        }
        if (folder.startsWith("~" + File.separator) || folder.equals("~")) {
            folder = System.getProperty("user.home") + folder.substring(1);
        }
        return Path.of(folder).toAbsolutePath().normalize();
    }

    /** Copies the sample campaign out of the campaign bundle. */
    static void seed(Path target) throws IOException {
        Bundle bundle = Platform.getBundle(CAMPAIGN_BUNDLE);
        if (bundle == null) {
            throw new IOException("The sample campaign is missing from this installation");
        }
        Enumeration<URL> entries = bundle.findEntries("campaign", "*", true);
        if (entries == null) {
            throw new IOException("The sample campaign is empty");
        }
        Files.createDirectories(target);
        while (entries.hasMoreElements()) {
            URL entry = entries.nextElement();
            String path = entry.getPath();
            int index = path.indexOf("/campaign/");
            if (index < 0 || path.endsWith("/")) {
                continue;
            }
            Path file = target.resolve(path.substring(index + "/campaign/".length())).normalize();
            if (!file.startsWith(target)) {
                continue;
            }
            Files.createDirectories(file.getParent());
            try (InputStream in = entry.openStream()) {
                Files.copy(in, file);
            }
        }
        QuestForgeUI.info("Seeded the sample campaign in " + target);
    }

    /** Opens the folder as the campaign project, creating the project if needed. */
    private static IProject open(IWorkspace workspace, Path folder) throws CoreException, IOException {
        Files.createDirectories(folder);
        IPath location = IPath.fromPath(folder);
        for (IProject existing : workspace.getRoot().getProjects()) {
            if (location.equals(existing.getLocation())) {
                if (!existing.isOpen()) {
                    existing.open(new NullProgressMonitor());
                }
                return existing;
            }
        }
        String name = folder.getFileName() == null ? "Campaign" : folder.getFileName().toString();
        IProject project = workspace.getRoot().getProject(name);
        for (int i = 2; project.exists(); i++) {
            project = workspace.getRoot().getProject(name + " (" + i + ")");
        }
        IProjectDescription description = workspace.newProjectDescription(project.getName());
        if (!location.equals(workspace.getRoot().getLocation().append(project.getName()))) {
            description.setLocation(location);
        }
        project.create(description, new NullProgressMonitor());
        project.open(new NullProgressMonitor());
        return project;
    }
}
