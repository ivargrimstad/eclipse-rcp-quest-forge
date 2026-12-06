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

import org.eclipse.jface.action.IAction;
import org.eclipse.ui.IActionBars;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.actions.ActionFactory;
import org.eclipse.ui.part.MultiPageEditorActionBarContributor;
import org.eclipse.ui.texteditor.ITextEditor;
import org.eclipse.ui.texteditor.ITextEditorActionConstants;

/** Hooks the Edit menu up to the JSON page; on the form page the text fields handle it themselves. */
public class DuckSheetEditorContributor extends MultiPageEditorActionBarContributor {

    private static final String[] ACTIONS = { ActionFactory.UNDO.getId(), ActionFactory.REDO.getId(),
            ActionFactory.CUT.getId(), ActionFactory.COPY.getId(), ActionFactory.PASTE.getId(),
            ActionFactory.DELETE.getId(), ActionFactory.SELECT_ALL.getId(), ActionFactory.FIND.getId() };

    @Override
    public void setActivePage(IEditorPart page) {
        IActionBars bars = getActionBars();
        if (bars == null) {
            return;
        }
        ITextEditor editor = page instanceof ITextEditor text ? text : null;
        for (String id : ACTIONS) {
            IAction action = editor == null ? null : editor.getAction(id);
            bars.setGlobalActionHandler(id, action);
        }
        bars.setGlobalActionHandler(ITextEditorActionConstants.GOTO_LINE,
                editor == null ? null : editor.getAction(ITextEditorActionConstants.GOTO_LINE));
        bars.updateActionBars();
    }
}
