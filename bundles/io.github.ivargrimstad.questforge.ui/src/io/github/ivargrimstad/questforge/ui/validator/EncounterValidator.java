/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.validator;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import org.eclipse.core.filebuffers.FileBuffers;
import org.eclipse.core.filebuffers.ITextFileBuffer;
import org.eclipse.core.filebuffers.LocationKind;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IResourceChangeEvent;
import org.eclipse.core.resources.IResourceChangeListener;
import org.eclipse.core.resources.IResourceDelta;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;

import io.github.ivargrimstad.questforge.core.QuestDiagnostic;
import io.github.ivargrimstad.questforge.core.QuestModel;
import io.github.ivargrimstad.questforge.core.QuestValidator;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.campaign.CampaignService;

/**
 * Checks {@code .quest} files and reports to the Problems view: deadly or empty encounters, unreadable foe lines,
 * unknown NPCs and suspicious dice. Open editors re-validate while you type (see the Quest editor's reconciler);
 * everything is re-validated whenever a duck's sheet or an NPC dossier changes.
 */
public final class EncounterValidator {

    public static final String MARKER_TYPE = "io.github.ivargrimstad.questforge.ui.problem";
    public static final String SOURCE = "Quest Forge";

    private final CampaignService campaign;
    /** Marker updates waiting to be written, per file. Only the latest one per file is kept. */
    private final Map<IFile, Pending> pending = new LinkedHashMap<>();
    /** What was last written per file, so unchanged results don't make the markers flicker. */
    private final Map<IFile, List<QuestDiagnostic>> written = new LinkedHashMap<>();
    private final Runnable campaignListener = this::validateAllLater;

    private record Pending(String text, List<QuestDiagnostic> diagnostics) {
    }

    private final Job markerJob = Job.createSystem("Updating Quest Forge problems", monitor -> {
        writeMarkers();
        return Status.OK_STATUS;
    });

    private final Job validateAllJob = Job.createSystem("Validating the Quest Forge campaign", monitor -> {
        validateAll();
        return Status.OK_STATUS;
    });

    private final IResourceChangeListener resourceListener = event -> {
        if (event.getType() != IResourceChangeEvent.POST_CHANGE || event.getDelta() == null) {
            return;
        }
        List<IFile> changed = new ArrayList<>();
        try {
            event.getDelta().accept(delta -> {
                IResource resource = delta.getResource();
                if (resource instanceof IFile file && QuestModel.QUEST_EXTENSION.equals(file.getFileExtension())
                        && (delta.getKind() == IResourceDelta.ADDED
                                || (delta.getFlags() & (IResourceDelta.CONTENT | IResourceDelta.REPLACED)) != 0)
                        && !isOpen(file)) {
                    changed.add(file);
                }
                return true;
            });
        } catch (CoreException e) {
            QuestForgeUI.log("Could not process a workspace change", e);
        }
        if (!changed.isEmpty()) {
            Job.createSystem("Validating quest files", monitor -> {
                changed.forEach(this::validateFile);
                return Status.OK_STATUS;
            }).schedule();
        }
    };

    public EncounterValidator(CampaignService campaign) {
        this.campaign = campaign;
        markerJob.setRule(ResourcesPlugin.getWorkspace().getRoot());
    }

    public void start() {
        campaign.addListener(campaignListener);
        ResourcesPlugin.getWorkspace().addResourceChangeListener(resourceListener, IResourceChangeEvent.POST_CHANGE);
        validateAllLater();
    }

    public void dispose() {
        campaign.removeListener(campaignListener);
        ResourcesPlugin.getWorkspace().removeResourceChangeListener(resourceListener);
    }

    public void validateAllLater() {
        validateAllJob.schedule(100);
    }

    /** Re-validates a file from disk (or its open editor), e.g. after its editor was closed without saving. */
    public void validateFileLater(IFile file) {
        if (file != null) {
            Job.createSystem("Validating " + file.getName(), monitor -> {
                validateFile(file);
                return Status.OK_STATUS;
            }).schedule();
        }
    }

    private void validateAll() {
        IProject root = campaign.root().orElse(null);
        if (root == null || !root.isAccessible()) {
            return;
        }
        List<IFile> files = new ArrayList<>();
        try {
            // The campaign folder and two levels below it, like the Theia app
            root.accept(resource -> {
                if (resource instanceof IFile file && QuestModel.QUEST_EXTENSION.equals(file.getFileExtension())) {
                    files.add(file);
                }
                return resource.getType() != IResource.FOLDER
                        || (!resource.getName().startsWith(".") && resource.getProjectRelativePath().segmentCount() < 2);
            });
        } catch (CoreException e) {
            QuestForgeUI.log("Could not list the quest files", e);
        }
        files.forEach(this::validateFile);
    }

    private static boolean isOpen(IFile file) {
        return FileBuffers.getTextFileBufferManager().getTextFileBuffer(file.getFullPath(), LocationKind.IFILE) != null;
    }

    private void validateFile(IFile file) {
        if (!file.exists()) {
            return;
        }
        ITextFileBuffer buffer = FileBuffers.getTextFileBufferManager().getTextFileBuffer(file.getFullPath(), LocationKind.IFILE);
        try {
            validate(file, buffer != null ? buffer.getDocument().get() : CampaignService.read(file));
        } catch (IOException | CoreException e) {
            QuestForgeUI.log("Could not read " + file.getFullPath(), e);
        }
    }

    /** Validates the given content of a file and updates its markers. Safe to call from any thread. */
    public void validate(IFile file, String text) {
        boolean isDossier = file.getParent() != null && QuestModel.NPC_FOLDER.equals(file.getParent().getName());
        Predicate<String> knownNpc = isDossier || campaign.npcs().isEmpty() ? null
                : slug -> campaign.findNpc(slug).isPresent();
        List<QuestDiagnostic> diagnostics = QuestValidator.validate(text, campaign.partySheets(), knownNpc);
        synchronized (pending) {
            pending.put(file, new Pending(text, diagnostics));
        }
        markerJob.schedule(50);
    }

    private void writeMarkers() {
        Map<IFile, Pending> work;
        synchronized (pending) {
            work = new LinkedHashMap<>(pending);
            pending.clear();
        }
        IWorkspace workspace = ResourcesPlugin.getWorkspace();
        try {
            workspace.run(monitor -> {
                for (Map.Entry<IFile, Pending> entry : work.entrySet()) {
                    IFile file = entry.getKey();
                    List<QuestDiagnostic> diagnostics = entry.getValue().diagnostics();
                    if (!file.exists() || diagnostics.equals(written.get(file)) && hasMarkers(file, diagnostics)) {
                        continue;
                    }
                    file.deleteMarkers(MARKER_TYPE, false, IResource.DEPTH_ZERO);
                    int[] lineStarts = lineStarts(entry.getValue().text());
                    for (QuestDiagnostic d : diagnostics) {
                        createMarker(file, d, lineStarts);
                    }
                    written.put(file, diagnostics);
                }
            }, null, IWorkspace.AVOID_UPDATE, null);
        } catch (CoreException e) {
            QuestForgeUI.log("Could not update the Quest Forge problems", e);
        }
    }

    private static boolean hasMarkers(IFile file, List<QuestDiagnostic> diagnostics) throws CoreException {
        return file.findMarkers(MARKER_TYPE, false, IResource.DEPTH_ZERO).length == diagnostics.size();
    }

    private static void createMarker(IFile file, QuestDiagnostic d, int[] lineStarts) throws CoreException {
        int lineStart = d.line() < lineStarts.length ? lineStarts[d.line()] : 0;
        IMarker marker = file.createMarker(MARKER_TYPE);
        marker.setAttributes(
                new String[] { IMarker.MESSAGE, IMarker.SEVERITY, IMarker.LINE_NUMBER, IMarker.CHAR_START,
                        IMarker.CHAR_END, IMarker.SOURCE_ID, IMarker.LOCATION, "code" },
                new Object[] { d.message(), severity(d.severity()), d.line() + 1, lineStart + d.start(),
                        lineStart + Math.max(d.end(), d.start() + 1), SOURCE, "line " + (d.line() + 1), d.code() });
    }

    private static int severity(QuestDiagnostic.Severity severity) {
        return switch (severity) {
            case ERROR -> IMarker.SEVERITY_ERROR;
            case WARNING -> IMarker.SEVERITY_WARNING;
            case INFO -> IMarker.SEVERITY_INFO;
        };
    }

    /** The offset at which every line starts, counting {@code \n} and {@code \r\n} line ends. */
    static int[] lineStarts(String text) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                starts.add(i + 1);
            }
        }
        return starts.stream().mapToInt(Integer::intValue).toArray();
    }
}
