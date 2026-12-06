/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.sheets;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.text.DocumentEvent;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IDocumentListener;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.IEditorSite;
import org.eclipse.ui.IFileEditorInput;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.editors.text.TextEditor;
import org.eclipse.ui.forms.editor.FormEditor;

import com.google.gson.JsonParseException;

import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.core.QuestModel;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.campaign.DuckSheetJson;

/**
 * A form editor for {@code *.duck.json} character sheets, with the raw JSON on a second page. Both pages edit the
 * same document. Changes made in the form are saved straight back to the file, so the encounter validator, the
 * initiative tracker and the NPC agent always see the same duck.
 */
public class DuckSheetEditor extends FormEditor {

    public static final String ID = "io.github.ivargrimstad.questforge.ui.duckSheetEditor";
    private static final int SAVE_DELAY_MILLIS = 400;

    private TextEditor jsonEditor;
    private DuckSheetPage sheetPage;
    private int jsonPageIndex;
    private IDocument document;
    private DuckSheet sheet;
    private String error;
    /** Set while the form writes the document, so that the change doesn't come back to the form. */
    private boolean writing;

    private final IDocumentListener documentListener = new IDocumentListener() {
        @Override
        public void documentAboutToBeChanged(DocumentEvent event) {
        }

        @Override
        public void documentChanged(DocumentEvent event) {
            if (!writing) {
                parse();
                if (sheetPage != null) {
                    sheetPage.refresh();
                }
            }
        }
    };

    private final Runnable autoSave = () -> {
        if (jsonEditor != null && jsonEditor.isDirty() && getContainer() != null && !getContainer().isDisposed()) {
            jsonEditor.doSave(null);
        }
    };

    @Override
    public void init(IEditorSite site, IEditorInput input) throws PartInitException {
        if (!(input instanceof IFileEditorInput)) {
            throw new PartInitException("Duck sheets can only be opened from the campaign folder.");
        }
        super.init(site, input);
        setPartName(input.getName().replace(QuestModel.DUCK_SHEET_SUFFIX, ""));
    }

    @Override
    protected void addPages() {
        try {
            jsonEditor = new TextEditor();
            sheetPage = new DuckSheetPage(this);
            addPage(sheetPage);
            jsonPageIndex = addPage(jsonEditor, getEditorInput());
            setPageText(jsonPageIndex, "{ } JSON");
            setPageImage(jsonPageIndex, QuestForgeUI.sharedImage("icons/json.svg"));
            document = jsonEditor.getDocumentProvider().getDocument(getEditorInput());
            document.addDocumentListener(documentListener);
            parse();
        } catch (PartInitException e) {
            QuestForgeUI.log("Could not open the duck sheet", e);
        }
    }

    private void parse() {
        try {
            sheet = DuckSheetJson.read(document.get()).normalize();
            error = null;
            if (!sheet.name.isBlank()) {
                setPartName(sheet.name);
            }
        } catch (JsonParseException | IllegalStateException e) {
            error = "This duck sheet could not be read: " + rootMessage(e);
        }
    }

    private static String rootMessage(Throwable e) {
        Throwable cause = e;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
    }

    /** The sheet as last read, or {@code null} if the JSON is broken; see {@link #error()}. */
    DuckSheet sheet() {
        return error == null ? sheet : null;
    }

    String error() {
        return error;
    }

    /** Writes the form's changes to the document and saves them shortly after. */
    void changed() {
        if (sheet == null || error != null) {
            return;
        }
        if (!sheet.name.isBlank()) {
            setPartName(sheet.name);
        }
        String json = DuckSheetJson.write(sheet);
        if (json.equals(document.get())) {
            return;
        }
        writing = true;
        try {
            document.replace(0, document.getLength(), json);
        } catch (org.eclipse.jface.text.BadLocationException e) {
            QuestForgeUI.log("Could not update the duck sheet", e);
        } finally {
            writing = false;
        }
        Display display = getSite().getShell().getDisplay();
        display.timerExec(-1, autoSave);
        display.timerExec(SAVE_DELAY_MILLIS, autoSave);
    }

    void showJson() {
        setActivePage(jsonPageIndex);
    }

    @Override
    public boolean isDirty() {
        return jsonEditor != null && jsonEditor.isDirty();
    }

    @Override
    public void doSave(IProgressMonitor monitor) {
        jsonEditor.doSave(monitor);
    }

    @Override
    public void doSaveAs() {
        // Duck sheets are saved in place
    }

    @Override
    public boolean isSaveAsAllowed() {
        return false;
    }

    @Override
    public void dispose() {
        if (getSite() != null) {
            getSite().getShell().getDisplay().timerExec(-1, autoSave);
        }
        if (isDirty() && error == null && sheet != null) {
            // A pending auto-save; don't lose the last edit
            autoSave.run();
        }
        if (document != null) {
            document.removeDocumentListener(documentListener);
        }
        super.dispose();
    }
}
