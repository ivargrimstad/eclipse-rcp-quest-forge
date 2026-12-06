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

import java.util.List;
import java.util.regex.Matcher;
import java.util.stream.Collectors;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.DefaultInformationControl;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IInformationControlCreator;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.ITextHover;
import org.eclipse.jface.text.ITextHoverExtension;
import org.eclipse.jface.text.ITextHoverExtension2;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.Region;
import org.eclipse.ui.editors.text.EditorsUI;

import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.core.DiceExpression;
import io.github.ivargrimstad.questforge.core.DiceMatch;
import io.github.ivargrimstad.questforge.core.DiceRoll;
import io.github.ivargrimstad.questforge.core.DiceStats;
import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.core.Encounter;
import io.github.ivargrimstad.questforge.core.EncounterAssessment;
import io.github.ivargrimstad.questforge.core.QuestModel;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.campaign.CampaignService;
import io.github.ivargrimstad.questforge.ui.campaign.NpcDossier;

/**
 * Hover a die to roll it, an {@code @mention} to meet the NPC, or an encounter heading to see how dangerous it is.
 * Elsewhere the hover shows the problems on the line.
 */
public class QuestTextHover implements ITextHover, ITextHoverExtension, ITextHoverExtension2 {

    private final ITextHover problems;

    public QuestTextHover(ITextHover problems) {
        this.problems = problems;
    }

    private record Hit(IRegion region, String html) {
    }

    @Override
    public IRegion getHoverRegion(ITextViewer viewer, int offset) {
        Hit hit = find(viewer.getDocument(), offset, false);
        return hit != null ? hit.region() : problems.getHoverRegion(viewer, offset);
    }

    @Override
    public Object getHoverInfo2(ITextViewer viewer, IRegion region) {
        Hit hit = find(viewer.getDocument(), region.getOffset(), true);
        if (hit != null) {
            return hit.html();
        }
        return problems instanceof ITextHoverExtension2 ext ? ext.getHoverInfo2(viewer, region)
                : problems.getHoverInfo(viewer, region);
    }

    @Override
    @Deprecated
    public String getHoverInfo(ITextViewer viewer, IRegion region) {
        Object info = getHoverInfo2(viewer, region);
        return info == null ? null : info.toString();
    }

    @Override
    public IInformationControlCreator getHoverControlCreator() {
        return parent -> new DefaultInformationControl(parent, EditorsUI.getTooltipAffordanceString());
    }

    private static Hit find(IDocument document, int offset, boolean withContent) {
        try {
            int lineNumber = document.getLineOfOffset(offset);
            IRegion lineRegion = document.getLineInformation(lineNumber);
            String line = document.get(lineRegion.getOffset(), lineRegion.getLength());
            int column = offset - lineRegion.getOffset();
            int lineStart = lineRegion.getOffset();

            for (DiceMatch dice : Dice.find(line)) {
                if (dice.start() <= column && column <= dice.end()) {
                    return new Hit(new Region(lineStart + dice.start(), dice.end() - dice.start()),
                            withContent ? diceHover(dice.expression()) : null);
                }
            }

            Matcher mention = QuestModel.MENTION.matcher(line);
            while (mention.find()) {
                if (mention.start() <= column && column <= mention.end()) {
                    return new Hit(new Region(lineStart + mention.start(), mention.end() - mention.start()),
                            withContent ? mentionHover(mention.group(1)) : null);
                }
            }

            if (QuestModel.ENCOUNTER_HEADING.matcher(line).matches()) {
                CampaignService campaign = QuestForgeUI.getDefault().campaign();
                for (Encounter encounter : QuestModel.parseEncounters(document.get())) {
                    if (encounter.line() == lineNumber) {
                        return new Hit(lineRegion, withContent ? encounterHover(encounter, campaign.partySheets()) : null);
                    }
                }
            }
        } catch (BadLocationException e) {
            // The document changed under the mouse
        }
        return null;
    }

    private static String diceHover(DiceExpression expression) {
        DiceRoll result = Dice.roll(expression);
        DiceStats stats = Dice.stats(expression);
        String details;
        if (expression.isQuack()) {
            details = "The Quack Die: counts the <i>Quack!</i> faces (2 of 6).";
        } else {
            details = "min " + stats.min() + " · avg " + QuestModel.formatNumber(Math.round(stats.average() * 10) / 10.0)
                    + " · max " + stats.max();
            if (!Dice.isStandardDie(expression)) {
                details += "<p>⚠️ <i>A d" + expression.sidesText() + "? Even the frogs find that odd.</i></p>";
            }
        }
        return "<b>🎲 " + escape(expression.text()) + "</b>: you rolled <b>" + result.total() + "</b>"
                + "<p><code>" + escape(Dice.describe(result)) + "</code></p>"
                + "<p>" + details + "</p>";
    }

    private static String mentionHover(String slug) {
        NpcDossier npc = QuestForgeUI.getDefault().campaign().findNpc(slug).orElse(null);
        if (npc == null) {
            return "<b>@" + escape(slug) + "</b>: no dossier found in <code>npcs/</code>. A mysterious stranger!";
        }
        String tagline = npc.tagline() == null || npc.tagline().isBlank() ? "" : "<p><i>" + escape(npc.tagline()) + "</i></p>";
        return "<b>🦆 " + escape(npc.name()) + "</b>" + tagline
                + "<p>Ask them anything in the NPC Chat (Quest → NPC Chat).</p>";
    }

    private static String encounterHover(Encounter encounter, List<DuckSheet> party) {
        EncounterAssessment a = QuestModel.assessEncounter(encounter, party);
        String foes = encounter.foes().isEmpty() ? "<i>No foes listed yet. Add a <code>foes:</code> line.</i>"
                : encounter.foes().stream()
                        .map(f -> "• " + QuestModel.foeEmoji(f.name()) + " " + f.count() + "× " + escape(f.name())
                                + " (threat " + escape(f.threatText()) + ")")
                        .collect(Collectors.joining("<br>"));
        return "<b>" + a.difficulty().icon() + " " + escape(encounter.name()) + "</b>: "
                + a.difficulty().label().toUpperCase(java.util.Locale.ROOT)
                + "<p>Threat <b>" + QuestModel.formatNumber(a.threat()) + "</b> vs. party power <b>" + a.partyPower()
                + "</b> (" + party.size() + " ducks)</p><p>" + foes + "</p>";
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
