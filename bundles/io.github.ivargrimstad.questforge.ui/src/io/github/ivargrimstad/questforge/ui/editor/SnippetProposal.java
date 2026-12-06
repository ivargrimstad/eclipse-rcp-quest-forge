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

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.DocumentEvent;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.contentassist.ICompletionProposal;
import org.eclipse.jface.text.contentassist.ICompletionProposalExtension2;
import org.eclipse.jface.text.contentassist.IContextInformation;
import org.eclipse.jface.text.link.LinkedModeModel;
import org.eclipse.jface.text.link.LinkedModeUI;
import org.eclipse.jface.text.link.LinkedPosition;
import org.eclipse.jface.text.link.LinkedPositionGroup;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Point;
import org.eclipse.ui.texteditor.link.EditorLinkedModeUI;

import io.github.ivargrimstad.questforge.ui.QuestForgeUI;

/**
 * A completion that inserts a snippet with {@code ${1:placeholder}} fields; Tab moves to the next field and
 * {@code $0} marks where the cursor ends up.
 */
public class SnippetProposal implements ICompletionProposal, ICompletionProposalExtension2 {

    private static final Pattern FIELD = Pattern.compile("\\$\\{(\\d+):([^}]*)\\}|\\$(\\d+)");

    private record Field(int number, int offset, int length) {
    }

    private final String name;
    private final String description;
    private final String text;
    private final List<Field> fields = new ArrayList<>();
    private final int replacementOffset;
    private final int replacementLength;
    private final Image image;
    private Point selection;

    public SnippetProposal(String name, String description, String snippet, int replacementOffset,
            int replacementLength, Image image) {
        this.name = name;
        this.description = description;
        this.replacementOffset = replacementOffset;
        this.replacementLength = replacementLength;
        this.image = image;
        StringBuilder expanded = new StringBuilder();
        Matcher matcher = FIELD.matcher(snippet);
        int last = 0;
        while (matcher.find()) {
            expanded.append(snippet, last, matcher.start());
            String value = matcher.group(2) == null ? "" : matcher.group(2);
            int number = Integer.parseInt(matcher.group(1) != null ? matcher.group(1) : matcher.group(3));
            fields.add(new Field(number, expanded.length(), value.length()));
            expanded.append(value);
            last = matcher.end();
        }
        expanded.append(snippet.substring(last));
        this.text = expanded.toString();
    }

    @Override
    public void apply(IDocument document) {
        try {
            document.replace(replacementOffset, replacementLength, text);
            selection = new Point(replacementOffset + text.length(), 0);
        } catch (BadLocationException e) {
            QuestForgeUI.log("Could not insert the snippet", e);
        }
    }

    @Override
    public void apply(ITextViewer viewer, char trigger, int stateMask, int offset) {
        IDocument document = viewer.getDocument();
        int length = replacementLength + Math.max(0, offset - (replacementOffset + replacementLength));
        try {
            document.replace(replacementOffset, length, text);
            int exit = replacementOffset + text.length();
            TreeMap<Integer, LinkedPositionGroup> groups = new TreeMap<>();
            for (Field field : fields) {
                if (field.number() == 0) {
                    exit = replacementOffset + field.offset();
                    continue;
                }
                groups.computeIfAbsent(field.number(), n -> new LinkedPositionGroup())
                        .addPosition(new LinkedPosition(document, replacementOffset + field.offset(), field.length(),
                                field.number() - 1));
            }
            if (groups.isEmpty()) {
                selection = new Point(exit, 0);
                return;
            }
            LinkedModeModel model = new LinkedModeModel();
            for (LinkedPositionGroup group : groups.values()) {
                model.addGroup(group);
            }
            model.forceInstall();
            LinkedModeUI ui = new EditorLinkedModeUI(model, viewer);
            ui.setExitPosition(viewer, exit, 0, Integer.MAX_VALUE);
            ui.setCyclingMode(LinkedModeUI.CYCLE_WHEN_NO_PARENT);
            ui.enter();
            Field first = fields.stream().filter(f -> f.number() == groups.firstKey()).findFirst().orElseThrow();
            selection = new Point(replacementOffset + first.offset(), first.length());
        } catch (BadLocationException e) {
            QuestForgeUI.log("Could not insert the snippet", e);
        }
    }

    @Override
    public Point getSelection(IDocument document) {
        return selection;
    }

    @Override
    public String getAdditionalProposalInfo() {
        return QuestTextHover.escape(text).replace("\n", "<br>");
    }

    @Override
    public String getDisplayString() {
        return name + " — " + description;
    }

    @Override
    public Image getImage() {
        return image;
    }

    @Override
    public IContextInformation getContextInformation() {
        return null;
    }

    @Override
    public void selected(ITextViewer viewer, boolean smartToggle) {
    }

    @Override
    public void unselected(ITextViewer viewer) {
    }

    @Override
    public boolean validate(IDocument document, int offset, DocumentEvent event) {
        try {
            String typed = document.get(replacementOffset, offset - replacementOffset);
            return name.startsWith(typed.toLowerCase(java.util.Locale.ROOT));
        } catch (BadLocationException e) {
            return false;
        }
    }
}
