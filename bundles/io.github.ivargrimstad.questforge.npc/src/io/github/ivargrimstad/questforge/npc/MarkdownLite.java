/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.npc;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyleRange;
import org.eclipse.swt.graphics.Color;

/** Just enough Markdown for NPC replies: **bold**, *stage directions* and "spoken words". */
final class MarkdownLite {

    record Styled(String text, List<StyleRange> styles) {
    }

    private static final Pattern MARKUP = Pattern.compile("\\*\\*([^*]+)\\*\\*|\\*([^*\\n]+)\\*|_([^_\\n]+)_|`([^`\\n]+)`");
    private static final Pattern SPEECH = Pattern.compile("[\"“][^\"”\\n]*[\"”]");

    private MarkdownLite() {
    }

    /** Removes the markup and styles the text, starting at {@code offset} in the transcript. */
    static Styled format(String markdown, int offset, Color italic, Color speech) {
        StringBuilder text = new StringBuilder();
        List<StyleRange> styles = new ArrayList<>();
        Matcher matcher = MARKUP.matcher(markdown);
        int last = 0;
        while (matcher.find()) {
            text.append(markdown, last, matcher.start());
            int start = text.length();
            if (matcher.group(1) != null) {
                text.append(matcher.group(1));
                styles.add(range(offset + start, matcher.group(1).length(), null, SWT.BOLD));
            } else {
                String content = matcher.group(2) != null ? matcher.group(2)
                        : matcher.group(3) != null ? matcher.group(3) : matcher.group(4);
                text.append(content);
                styles.add(range(offset + start, content.length(), italic, SWT.ITALIC));
            }
            last = matcher.end();
        }
        text.append(markdown.substring(last));
        Matcher quotes = SPEECH.matcher(text);
        List<StyleRange> speeches = new ArrayList<>();
        while (quotes.find()) {
            speeches.add(range(offset + quotes.start(), quotes.end() - quotes.start(), speech, SWT.NORMAL));
        }
        // Speech goes underneath; bold and italic pieces inside it win
        List<StyleRange> all = new ArrayList<>(speeches);
        all.addAll(styles);
        return new Styled(text.toString(), all);
    }

    private static StyleRange range(int start, int length, Color color, int style) {
        StyleRange range = new StyleRange(start, length, color, null, style);
        return range;
    }
}
