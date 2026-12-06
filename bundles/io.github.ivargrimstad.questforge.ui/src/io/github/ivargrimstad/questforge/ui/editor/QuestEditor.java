/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.editor;

import java.util.ListResourceBundle;
import java.util.ResourceBundle;

import org.eclipse.core.resources.IFile;
import org.eclipse.jface.action.IAction;
import org.eclipse.jface.text.source.ISourceViewer;
import org.eclipse.jface.text.source.ISourceViewerExtension5;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IFileEditorInput;
import org.eclipse.ui.editors.text.TextEditor;
import org.eclipse.ui.texteditor.ContentAssistAction;
import org.eclipse.ui.texteditor.ITextEditorActionDefinitionIds;

import io.github.ivargrimstad.questforge.ui.QuestForgeUI;

/** The editor for {@code .quest} session notes and NPC dossiers. */
public class QuestEditor extends TextEditor {

    public static final String ID = "io.github.ivargrimstad.questforge.ui.questEditor";
    private static final String CONTENT_ASSIST = "ContentAssistProposal";

    private static final ResourceBundle MESSAGES = new ListResourceBundle() {
        @Override
        protected Object[][] getContents() {
            return new Object[][] {
                    { CONTENT_ASSIST + ".label", "Content Assist" },
                    { CONTENT_ASSIST + ".tooltip", "Content Assist" },
                    { CONTENT_ASSIST + ".description", "Suggest NPCs, party members and snippets" } };
        }
    };

    /** Code minings show party-dependent difficulty, so refresh them when the party changes. */
    private final Runnable campaignListener = this::updateCodeMinings;

    @Override
    protected void initializeEditor() {
        super.initializeEditor();
        setSourceViewerConfiguration(new QuestSourceViewerConfiguration(this, getPreferenceStore()));
    }

    @Override
    public void createPartControl(Composite parent) {
        super.createPartControl(parent);
        // Not in initializeEditor(): that runs in the constructor, before the fields are set
        QuestForgeUI.getDefault().campaign().addListener(campaignListener);
    }

    @Override
    protected void createActions() {
        super.createActions();
        IAction action = new ContentAssistAction(MESSAGES, CONTENT_ASSIST + ".", this);
        action.setActionDefinitionId(ITextEditorActionDefinitionIds.CONTENT_ASSIST_PROPOSALS);
        setAction(CONTENT_ASSIST, action);
        markAsStateDependentAction(CONTENT_ASSIST, true);
    }

    /** The edited file, or {@code null} for a file outside the workspace. */
    public IFile getFile() {
        return getEditorInput() instanceof IFileEditorInput input ? input.getFile() : null;
    }

    /** Recomputes the code minings; safe to call from any thread. */
    public void updateCodeMinings() {
        Display display = Display.getDefault();
        display.asyncExec(() -> {
            ISourceViewer viewer = getSourceViewer();
            if (viewer instanceof ISourceViewerExtension5 ext && viewer.getTextWidget() != null
                    && !viewer.getTextWidget().isDisposed()) {
                ext.updateCodeMinings();
            }
        });
    }

    @Override
    public void dispose() {
        IFile file = getFile();
        QuestForgeUI ui = QuestForgeUI.getDefault();
        ui.campaign().removeListener(campaignListener);
        super.dispose();
        // Closed without saving? Then the problems should describe the file on disk again.
        if (file != null) {
            ui.validator().validateFileLater(file);
        }
    }
}
