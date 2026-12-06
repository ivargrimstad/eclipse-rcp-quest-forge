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
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.TextAttribute;
import org.eclipse.jface.text.rules.IToken;
import org.eclipse.jface.text.rules.ITokenScanner;
import org.eclipse.jface.text.rules.Token;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;

import io.github.ivargrimstad.questforge.core.QuestHighlighter;
import io.github.ivargrimstad.questforge.core.QuestHighlighter.Segment;
import io.github.ivargrimstad.questforge.ui.PondColors;

/** Colors {@code .quest} files the way the Theia app's "Pond at Dusk" theme does. */
public class QuestTokenScanner implements ITokenScanner {

    private static final Map<QuestHighlighter.Token, IToken> TOKENS = new EnumMap<>(QuestHighlighter.Token.class);

    static {
        put(QuestHighlighter.Token.HEADING_PUNCTUATION, PondColors.HEADING_PUNCT, SWT.NORMAL);
        put(QuestHighlighter.Token.HEADING, PondColors.DUCK, SWT.BOLD);
        put(QuestHighlighter.Token.ENCOUNTER_KEYWORD, PondColors.DANGER, SWT.BOLD);
        put(QuestHighlighter.Token.ENCOUNTER_NAME, PondColors.ENCOUNTER_NAME, SWT.BOLD);
        put(QuestHighlighter.Token.QUOTE, PondColors.MIST, SWT.ITALIC);
        put(QuestHighlighter.Token.DICE, PondColors.BEAK, SWT.BOLD);
        put(QuestHighlighter.Token.NUMBER, PondColors.BEAK, SWT.NORMAL);
        put(QuestHighlighter.Token.OPERATOR, PondColors.LILY, SWT.NORMAL);
        put(QuestHighlighter.Token.LABEL, PondColors.SKY, SWT.BOLD);
        put(QuestHighlighter.Token.FOE, PondColors.FOE, SWT.NORMAL);
        put(QuestHighlighter.Token.NPC, PondColors.MOSS, TextAttribute.UNDERLINE);
        put(QuestHighlighter.Token.BOLD, null, SWT.BOLD);
        put(QuestHighlighter.Token.ITALIC, PondColors.ITALIC, SWT.ITALIC);
        put(QuestHighlighter.Token.STRING, PondColors.STRING, SWT.NORMAL);
        put(QuestHighlighter.Token.LIST, PondColors.DUCK, SWT.NORMAL);
    }

    private static void put(QuestHighlighter.Token token, Color color, int style) {
        TOKENS.put(token, new Token(new TextAttribute(color, null, style)));
    }

    private record Piece(int offset, int length, IToken token) {
    }

    private final List<Piece> pieces = new ArrayList<>();
    private int index;
    private Piece current;

    @Override
    public void setRange(IDocument document, int offset, int length) {
        pieces.clear();
        index = 0;
        current = null;
        int end = offset + length;
        try {
            int position = offset;
            int firstLine = document.getLineOfOffset(offset);
            int lastLine = document.getLineOfOffset(Math.max(offset, end - 1));
            for (int line = firstLine; line <= lastLine; line++) {
                IRegion region = document.getLineInformation(line);
                String text = document.get(region.getOffset(), region.getLength());
                for (Segment segment : QuestHighlighter.highlight(text)) {
                    int start = Math.max(region.getOffset() + segment.start(), position);
                    int stop = Math.min(region.getOffset() + segment.end(), end);
                    if (stop <= start) {
                        continue;
                    }
                    if (start > position) {
                        pieces.add(new Piece(position, start - position, Token.UNDEFINED));
                    }
                    pieces.add(new Piece(start, stop - start, TOKENS.get(segment.token())));
                    position = stop;
                }
            }
            if (position < end) {
                pieces.add(new Piece(position, end - position, Token.UNDEFINED));
            }
        } catch (BadLocationException e) {
            pieces.clear();
            pieces.add(new Piece(offset, length, Token.UNDEFINED));
        }
    }

    @Override
    public IToken nextToken() {
        if (index >= pieces.size()) {
            current = null;
            return Token.EOF;
        }
        current = pieces.get(index++);
        return current.token();
    }

    @Override
    public int getTokenOffset() {
        return current == null ? 0 : current.offset();
    }

    @Override
    public int getTokenLength() {
        return current == null ? 0 : current.length();
    }
}
