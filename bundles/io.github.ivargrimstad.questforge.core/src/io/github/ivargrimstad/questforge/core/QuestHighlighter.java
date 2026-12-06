/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.core;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Splits a line of a {@code .quest} file into highlighted pieces. A port of the Theia app's TextMate grammar: at each
 * position the earliest match wins, and on a tie the rule listed first.
 */
public final class QuestHighlighter {

    /** What a piece of text is, which decides its color. */
    public enum Token {
        HEADING_PUNCTUATION, HEADING, ENCOUNTER_KEYWORD, ENCOUNTER_NAME, QUOTE, DICE, NUMBER, OPERATOR, LABEL, FOE, NPC,
        BOLD, ITALIC, STRING, LIST
    }

    /** A highlighted piece of a line; offsets are relative to the start of the line. */
    public record Segment(int start, int end, Token token) {
    }

    private record Capture(int group, Token token) {
    }

    private enum Kind {
        /** Colors the whole match or some of its groups. */
        MATCH,
        /** Colors the groups, then the rest of the line follows the foe rules. */
        FOES
    }

    private record Rule(Pattern pattern, Token whole, Kind kind, Capture... captures) {
        Rule(Pattern pattern, Token whole, Capture... captures) {
            this(pattern, whole, Kind.MATCH, captures);
        }
    }

    private static Capture capture(int group, Token token) {
        return new Capture(group, token);
    }

    private static final List<Rule> LINE_RULES = List.of(
            // encounterHeading
            new Rule(Pattern.compile("^(#{1,6})\\s*(Encounter:)(.*)$"), null, capture(1, Token.HEADING_PUNCTUATION),
                    capture(2, Token.ENCOUNTER_KEYWORD), capture(3, Token.ENCOUNTER_NAME)),
            // heading
            new Rule(Pattern.compile("^(#{1,6})\\s+(.*)$"), null, capture(1, Token.HEADING_PUNCTUATION),
                    capture(2, Token.HEADING)),
            // quote
            new Rule(Pattern.compile("^>.*$"), Token.QUOTE),
            // foes
            new Rule(Pattern.compile("^\\s*(foes:)"), null, Kind.FOES, capture(1, Token.LABEL)),
            // label
            new Rule(Pattern.compile("^\\s*(Read aloud|GM note|Secret|Loot|Hook|Personality|Wants|Voice|Secrets?|Mannerisms"
                    + "|Location|Role|Party|Treasure|Knows|Looks|Tactics):"), null, capture(1, Token.LABEL)),
            // inline
            new Rule(Pattern.compile("\\b\\d{0,2}d(?:\\d{1,3}|%|Q)(?:\\s*[+-]\\s*\\d{1,3})?(?!\\w)"), Token.DICE),
            new Rule(Pattern.compile("\\bDC\\s*\\d+\\b"), Token.OPERATOR),
            new Rule(Pattern.compile("@[a-z][a-z0-9-]*"), Token.NPC),
            new Rule(Pattern.compile("\\*\\*[^*]+\\*\\*"), Token.BOLD),
            new Rule(Pattern.compile("(?<![*\\w])\\*[^*]+\\*(?![*\\w])"), Token.ITALIC),
            new Rule(Pattern.compile("\"[^\"]*\""), Token.STRING),
            new Rule(Pattern.compile("^\\s*[-*]\\s"), Token.LIST));

    private static final List<Rule> FOE_RULES = List.of(
            new Rule(Pattern.compile("\\b(\\d+)\\s*(x)\\b"), null, capture(1, Token.NUMBER), capture(2, Token.OPERATOR)),
            new Rule(Pattern.compile("\\((threat)\\s+([\\d/.]+)\\)"), null, capture(1, Token.OPERATOR),
                    capture(2, Token.NUMBER)),
            new Rule(Pattern.compile("[A-Za-z][A-Za-z ' -]*?(?=\\s*\\()"), Token.FOE));

    private QuestHighlighter() {
    }

    /** The highlighted pieces of one line (without its line break), in order and without overlaps. */
    public static List<Segment> highlight(String line) {
        List<Segment> segments = new ArrayList<>();
        scan(line, 0, LINE_RULES, segments);
        return segments;
    }

    private static void scan(String line, int from, List<Rule> rules, List<Segment> segments) {
        int position = from;
        while (position < line.length()) {
            Rule best = null;
            Matcher bestMatch = null;
            for (Rule rule : rules) {
                Matcher matcher = rule.pattern().matcher(line);
                // ^ only matches at the real start of the line, and lookbehinds see the text before the position
                matcher.useAnchoringBounds(false).useTransparentBounds(true).region(position, line.length());
                if (matcher.find() && matcher.end() > matcher.start()
                        && (bestMatch == null || matcher.start() < bestMatch.start())) {
                    best = rule;
                    bestMatch = matcher;
                }
            }
            if (best == null) {
                return;
            }
            if (best.whole() != null) {
                segments.add(new Segment(bestMatch.start(), bestMatch.end(), best.whole()));
            }
            for (Capture capture : best.captures()) {
                int start = bestMatch.start(capture.group());
                if (start >= 0 && bestMatch.end(capture.group()) > start) {
                    segments.add(new Segment(start, bestMatch.end(capture.group()), capture.token()));
                }
            }
            if (best.kind() == Kind.FOES) {
                scan(line, bestMatch.end(), FOE_RULES, segments);
                return;
            }
            position = bestMatch.end();
        }
    }
}
