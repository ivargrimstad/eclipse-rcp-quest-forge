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
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.codemining.AbstractCodeMiningProvider;
import org.eclipse.jface.text.codemining.ICodeMining;
import org.eclipse.jface.text.codemining.LineHeaderCodeMining;
import org.eclipse.swt.events.MouseEvent;

import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.core.DiceMatch;
import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.core.Encounter;
import io.github.ivargrimstad.questforge.core.EncounterAssessment;
import io.github.ivargrimstad.questforge.core.QuestModel;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.initiative.InitiativeView;

/**
 * The clickable lines above encounters and dice: "⚔️ Start encounter" fills the initiative tracker and rolls
 * initiative; "🎲 Roll d20+2 vs DC 12" rolls the dice into the Dice Log.
 */
public class QuestCodeMiningProvider extends AbstractCodeMiningProvider {

    private static final Pattern FOES = Pattern.compile("^\\s*foes:", Pattern.CASE_INSENSITIVE);
    private static final Pattern DC = Pattern.compile("\\bDC\\s*(\\d+)");
    private static final int MAX_DICE_PER_LINE = 4;

    @Override
    public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
        IDocument document = viewer.getDocument();
        if (document == null) {
            return CompletableFuture.completedFuture(List.of());
        }
        String text = document.get();
        List<DuckSheet> party = QuestForgeUI.getDefault().campaign().partySheets();
        return CompletableFuture.supplyAsync(() -> minings(document, text, party));
    }

    private List<ICodeMining> minings(IDocument document, String text, List<DuckSheet> party) {
        List<ICodeMining> minings = new ArrayList<>();
        try {
            for (Encounter encounter : QuestModel.parseEncounters(text)) {
                EncounterAssessment a = QuestModel.assessEncounter(encounter, party);
                minings.add(mining(encounter.line(), document,
                        "⚔️ Start encounter (" + a.difficulty().icon() + " " + a.difficulty().label() + ")",
                        e -> startEncounter(encounter)));
            }
            String[] lines = QuestModel.lines(text);
            for (int lineNumber = 0; lineNumber < lines.length; lineNumber++) {
                String line = lines[lineNumber];
                if (FOES.matcher(line).find()) {
                    continue;
                }
                List<DiceMatch> dice = Dice.find(line);
                for (DiceMatch match : dice.subList(0, Math.min(MAX_DICE_PER_LINE, dice.size()))) {
                    Matcher dc = DC.matcher(line.substring(match.end()));
                    String notation = match.expression().text();
                    String label = checkLabel(line, match.start());
                    minings.add(mining(lineNumber, document,
                            "🎲 Roll " + notation + (dc.find() ? " vs DC " + dc.group(1) : ""),
                            e -> QuestForgeUI.getDefault().diceLog().roll(notation, label)));
                }
            }
        } catch (BadLocationException e) {
            // The document changed while we looked at it; the next reconcile brings fresh minings
        }
        return minings;
    }

    private LineHeaderCodeMining mining(int line, IDocument document, String label, Consumer<MouseEvent> action)
            throws BadLocationException {
        LineHeaderCodeMining mining = new LineHeaderCodeMining(line, document, this, action) {
        };
        mining.setLabel(label);
        return mining;
    }

    private static void startEncounter(Encounter encounter) {
        QuestForgeUI ui = QuestForgeUI.getDefault();
        ui.tracker().startEncounter(encounter.name(), encounter.foes(), ui.campaign().partySheets());
        InitiativeView.open(false);
    }

    /** Uses the text before the dice as a label, e.g. "Perception check: d20+2". */
    static String checkLabel(String line, int end) {
        String text = line.substring(0, end).replaceAll("^[\\s>*-]+", "").replaceAll("[:(]\\s*$", "")
                .replace("**", "").trim();
        return !text.isEmpty() && text.length() <= 40 ? text : null;
    }
}
