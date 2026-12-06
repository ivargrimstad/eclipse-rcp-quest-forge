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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.contentassist.CompletionProposal;
import org.eclipse.jface.text.contentassist.ICompletionProposal;
import org.eclipse.jface.text.contentassist.IContentAssistProcessor;
import org.eclipse.jface.text.contentassist.IContextInformation;
import org.eclipse.jface.text.contentassist.IContextInformationValidator;

import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.campaign.CampaignService;
import io.github.ivargrimstad.questforge.ui.campaign.NpcDossier;

/** Type {@code @} for NPCs; anywhere else, snippets for encounters and checks and the names of the party. */
public class QuestCompletionProcessor implements IContentAssistProcessor {

    private static final Pattern MENTION = Pattern.compile("@([a-z0-9-]*)$");
    private static final Pattern WORD = Pattern.compile("[\\w-]*$");

    @Override
    public ICompletionProposal[] computeCompletionProposals(ITextViewer viewer, int offset) {
        IDocument document = viewer.getDocument();
        try {
            IRegion line = document.getLineInformationOfOffset(offset);
            String prefix = document.get(line.getOffset(), offset - line.getOffset());
            CampaignService campaign = QuestForgeUI.getDefault().campaign();
            List<ICompletionProposal> proposals = new ArrayList<>();

            Matcher mention = MENTION.matcher(prefix);
            if (mention.find()) {
                int start = offset - mention.group().length();
                for (NpcDossier npc : campaign.npcs()) {
                    if (npc.slug().startsWith(mention.group(1))) {
                        String text = "@" + npc.slug();
                        proposals.add(new CompletionProposal(text, start, mention.group().length(), text.length(),
                                QuestForgeUI.sharedImage("icons/duck.svg"), text + " — " + npc.name(), null,
                                npc.tagline() == null ? npc.name() : npc.tagline()));
                    }
                }
                return proposals.toArray(ICompletionProposal[]::new);
            }

            Matcher word = WORD.matcher(prefix);
            String typed = word.find() ? word.group() : "";
            int start = offset - typed.length();
            String lower = typed.toLowerCase(java.util.Locale.ROOT);
            if ("encounter".startsWith(lower)) {
                proposals.add(new SnippetProposal("encounter", "New encounter block",
                        "## Encounter: ${1:Trouble at the Reeds}\nfoes: ${2:3}x ${3:Rat Bandit} (threat ${4:1/4})\n$0",
                        start, typed.length(), QuestForgeUI.sharedImage("icons/initiative.svg")));
            }
            if ("check".startsWith(lower)) {
                proposals.add(new SnippetProposal("check", "Ability check",
                        "${1:Instinct} check: d20${2:+2} vs DC ${3:12}", start, typed.length(),
                        QuestForgeUI.sharedImage("icons/dice.svg")));
            }
            for (DuckSheet duck : campaign.partySheets()) {
                if (duck.name != null && duck.name.toLowerCase(java.util.Locale.ROOT).startsWith(lower)) {
                    String detail = duck.portraitOrDefault() + " Level " + duck.level + " " + duck.calling + " · init "
                            + Dice.formatModifier(duck.initiativeBonus);
                    proposals.add(new CompletionProposal(duck.name, start, typed.length(), duck.name.length(),
                            QuestForgeUI.sharedImage("icons/duck.svg"), duck.name + " — " + detail, null, detail));
                }
            }
            return proposals.toArray(ICompletionProposal[]::new);
        } catch (BadLocationException e) {
            return new ICompletionProposal[0];
        }
    }

    @Override
    public IContextInformation[] computeContextInformation(ITextViewer viewer, int offset) {
        return null;
    }

    @Override
    public char[] getCompletionProposalAutoActivationCharacters() {
        return new char[] { '@' };
    }

    @Override
    public char[] getContextInformationAutoActivationCharacters() {
        return null;
    }

    @Override
    public String getErrorMessage() {
        return null;
    }

    @Override
    public IContextInformationValidator getContextInformationValidator() {
        return null;
    }
}
