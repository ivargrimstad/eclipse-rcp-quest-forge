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

import org.eclipse.core.resources.IFile;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.reconciler.DirtyRegion;
import org.eclipse.jface.text.reconciler.IReconcilingStrategy;

import io.github.ivargrimstad.questforge.ui.QuestForgeUI;

/** Validates the open file while you type, and refreshes the code minings. */
public class QuestReconcilingStrategy implements IReconcilingStrategy {

    private final QuestEditor editor;
    private IDocument document;

    public QuestReconcilingStrategy(QuestEditor editor) {
        this.editor = editor;
    }

    @Override
    public void setDocument(IDocument document) {
        this.document = document;
    }

    @Override
    public void reconcile(DirtyRegion dirtyRegion, IRegion subRegion) {
        reconcile(subRegion);
    }

    @Override
    public void reconcile(IRegion partition) {
        IFile file = editor.getFile();
        if (document != null && file != null) {
            QuestForgeUI.getDefault().validator().validate(file, document.get());
        }
        editor.updateCodeMinings();
    }
}
