/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.campaign;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceChangeEvent;
import org.eclipse.core.resources.IResourceChangeListener;
import org.eclipse.core.resources.IResourceDelta;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.ListenerList;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;

import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.core.QuestModel;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;

/**
 * Knows the campaign that is open in the workspace: the party of ducks ({@code party/*.duck.json}) and the NPC
 * dossiers ({@code npcs/*.quest}). Reloads when those files change and tells its listeners.
 */
public final class CampaignService {

    private static final Pattern TITLE = Pattern.compile("^#\\s+(.+)$", Pattern.MULTILINE);
    private static final Pattern TAGLINE = Pattern.compile("^>\\s*(.+)$", Pattern.MULTILINE);

    private final ListenerList<Runnable> listeners = new ListenerList<>();
    private final AtomicBoolean loaded = new AtomicBoolean();
    private volatile IProject root;
    private volatile List<PartyMember> party = List.of();
    private volatile List<NpcDossier> npcs = List.of();

    private final Job reloadJob = Job.createSystem("Loading the Quest Forge campaign", monitor -> {
        reload();
        return Status.OK_STATUS;
    });

    private final IResourceChangeListener resourceListener = event -> {
        if (event.getType() == IResourceChangeEvent.POST_CHANGE && isRelevant(event.getDelta())) {
            reloadJob.schedule(150);
        }
    };

    public void start() {
        ResourcesPlugin.getWorkspace().addResourceChangeListener(resourceListener, IResourceChangeEvent.POST_CHANGE);
        reloadJob.schedule();
    }

    public void dispose() {
        ResourcesPlugin.getWorkspace().removeResourceChangeListener(resourceListener);
        reloadJob.cancel();
    }

    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    /** Loads the campaign now if it has never been loaded, so callers can rely on the party and NPCs. */
    public void ensureLoaded() {
        if (!loaded.get()) {
            reload();
        }
    }

    /** The project that holds the campaign, if any. */
    public Optional<IProject> root() {
        ensureLoaded();
        return Optional.ofNullable(root);
    }

    public List<PartyMember> party() {
        ensureLoaded();
        return party;
    }

    public List<DuckSheet> partySheets() {
        return party().stream().map(PartyMember::sheet).toList();
    }

    public List<NpcDossier> npcs() {
        ensureLoaded();
        return npcs;
    }

    /** Finds an NPC by slug or name, e.g. {@code madame-mallard}, {@code @grimble} or {@code Old Quackers}. */
    public Optional<NpcDossier> findNpc(String slugOrName) {
        String key = slugOrName == null ? "" : slugOrName.toLowerCase(Locale.ROOT).replaceFirst("^@", "").trim();
        List<NpcDossier> all = npcs();
        Optional<NpcDossier> exact = all.stream()
                .filter(npc -> npc.slug().equals(key) || npc.name().toLowerCase(Locale.ROOT).equals(key)).findFirst();
        if (exact.isPresent() || key.isEmpty()) {
            return exact;
        }
        String slugKey = key.replaceAll("\\s+", "-");
        return all.stream()
                .filter(npc -> npc.name().toLowerCase(Locale.ROOT).contains(key) || npc.slug().contains(slugKey))
                .findFirst();
    }

    private synchronized void reload() {
        IProject project = findCampaignProject();
        List<PartyMember> newParty = new ArrayList<>();
        List<NpcDossier> newNpcs = new ArrayList<>();
        if (project != null) {
            for (IFile file : listFiles(project.getFolder(QuestModel.PARTY_FOLDER), QuestModel.DUCK_SHEET_SUFFIX)) {
                try {
                    newParty.add(new PartyMember(file, DuckSheetJson.read(read(file))));
                } catch (RuntimeException | IOException | CoreException e) {
                    // A sheet that can't be read is left out; the sheet editor explains what is wrong with it
                }
            }
            for (IFile file : listFiles(project.getFolder(QuestModel.NPC_FOLDER), "." + QuestModel.QUEST_EXTENSION)) {
                try {
                    newNpcs.add(dossier(file));
                } catch (IOException | CoreException e) {
                    QuestForgeUI.log("Could not read " + file.getFullPath(), e);
                }
            }
        }
        root = project;
        party = List.copyOf(newParty);
        npcs = List.copyOf(newNpcs);
        loaded.set(true);
        for (Runnable listener : listeners) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                QuestForgeUI.log("A campaign listener failed", e);
            }
        }
    }

    private static NpcDossier dossier(IFile file) throws IOException, CoreException {
        String content = read(file);
        String slug = file.getFullPath().removeFileExtension().lastSegment();
        Matcher title = TITLE.matcher(content);
        Matcher tagline = TAGLINE.matcher(content);
        String name = title.find() ? title.group(1).trim() : QuestModel.slugToName(slug);
        return new NpcDossier(slug, file, name, tagline.find() ? tagline.group(1).trim() : "", content);
    }

    /** The first open project with a party or NPCs folder, or else the first open project. */
    private static IProject findCampaignProject() {
        IProject[] projects = ResourcesPlugin.getWorkspace().getRoot().getProjects();
        List<IProject> open = Arrays.stream(projects).filter(IProject::isAccessible)
                .sorted(Comparator.comparing(IProject::getName)).toList();
        return open.stream()
                .filter(p -> p.getFolder(QuestModel.PARTY_FOLDER).exists() || p.getFolder(QuestModel.NPC_FOLDER).exists())
                .findFirst().orElse(open.isEmpty() ? null : open.get(0));
    }

    private static List<IFile> listFiles(IFolder folder, String suffix) {
        if (!folder.exists()) {
            return List.of();
        }
        try {
            return Arrays.stream(folder.members()).filter(r -> r.getType() == IResource.FILE)
                    .filter(r -> r.getName().endsWith(suffix)).map(IFile.class::cast)
                    .sorted(Comparator.comparing(IFile::getName)).toList();
        } catch (CoreException e) {
            return List.of();
        }
    }

    public static String read(IFile file) throws IOException, CoreException {
        Charset charset;
        try {
            charset = Charset.forName(file.getCharset());
        } catch (RuntimeException e) {
            charset = StandardCharsets.UTF_8;
        }
        try (InputStream in = file.getContents(true)) {
            return new String(in.readAllBytes(), charset);
        }
    }

    private static boolean isRelevant(IResourceDelta delta) {
        if (delta == null) {
            return false;
        }
        boolean[] relevant = { false };
        try {
            delta.accept(d -> {
                IResource resource = d.getResource();
                if (resource.getType() == IResource.PROJECT && (d.getKind() != IResourceDelta.CHANGED
                        || (d.getFlags() & (IResourceDelta.OPEN | IResourceDelta.DESCRIPTION)) != 0)) {
                    relevant[0] = true;
                } else if (resource.getType() == IResource.FOLDER && isCampaignFolder((IContainer) resource)
                        && d.getKind() != IResourceDelta.CHANGED) {
                    relevant[0] = true;
                } else if (resource.getType() == IResource.FILE) {
                    String name = resource.getName();
                    if (name.endsWith(QuestModel.DUCK_SHEET_SUFFIX) || (isCampaignFolder(resource.getParent())
                            && QuestModel.NPC_FOLDER.equals(resource.getParent().getName())
                            && QuestModel.QUEST_EXTENSION.equals(resource.getFileExtension()))) {
                        relevant[0] = true;
                    }
                }
                return !relevant[0];
            });
        } catch (CoreException e) {
            return true;
        }
        return relevant[0];
    }

    private static boolean isCampaignFolder(IContainer folder) {
        return folder != null && folder.getParent() != null && folder.getParent().getType() == IResource.PROJECT
                && (QuestModel.PARTY_FOLDER.equals(folder.getName()) || QuestModel.NPC_FOLDER.equals(folder.getName()));
    }
}
