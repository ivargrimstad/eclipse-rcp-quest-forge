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

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.IToolBarManager;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.resource.FontDescriptor;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.resource.LocalResourceManager;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyleRange;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.part.ViewPart;

import io.github.ivargrimstad.questforge.ui.PondColors;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;

/** Talk to the NPCs: the game master types what the players say or do, and the addressed NPC answers. */
public class NpcChatView extends ViewPart {

    public static final String ID = "io.github.ivargrimstad.questforge.npc.chat";
    private static final String WELCOME = "🦆 Talk to any NPC of your campaign, e.g.\n"
            + "    Grimble, where were you when the bread vanished?\n"
            + "    Pip tries to bribe Madame Mallard with a crust.\n"
            + "Write (GM) to step out of the story. Enter sends, Shift+Enter starts a new line.\n";

    private static NpcAgent sharedAgent;

    private StyledText transcript;
    private Text input;
    private Button send;
    private Font bold;
    private boolean busy;
    private int replyStart = -1;
    private final StringBuilder reply = new StringBuilder();

    /** One agent per application, so the conversation survives closing the view. */
    static synchronized NpcAgent agent() {
        if (sharedAgent == null) {
            sharedAgent = new NpcAgent(AnthropicCredentials::createClient, new NpcTools(new CampaignWorld()));
        }
        return sharedAgent;
    }

    public static NpcChatView open() {
        IWorkbenchPage page = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage();
        try {
            return (NpcChatView) page.showView(ID);
        } catch (PartInitException e) {
            NpcAgent.log("Could not open the NPC Chat", e);
            return null;
        }
    }

    @Override
    public void createPartControl(Composite parent) {
        LocalResourceManager resources = new LocalResourceManager(JFaceResources.getResources(), parent);
        bold = resources.create(FontDescriptor.createFrom(parent.getFont()).setStyle(SWT.BOLD));
        GridLayoutFactory.fillDefaults().numColumns(2).margins(6, 6).spacing(6, 6).applyTo(parent);

        transcript = new StyledText(parent, SWT.MULTI | SWT.WRAP | SWT.V_SCROLL | SWT.READ_ONLY);
        transcript.setMargins(8, 8, 8, 8);
        transcript.setLineSpacing(3);
        PondColors.style(transcript, "qf-chat", PondColors.FOAM, PondColors.WATER);
        GridDataFactory.fillDefaults().grab(true, true).span(2, 1).applyTo(transcript);
        append(WELCOME, PondColors.MIST, SWT.ITALIC);

        input = new Text(parent, SWT.MULTI | SWT.WRAP | SWT.V_SCROLL | SWT.BORDER);
        input.setMessage("What do the players say or do?");
        GridDataFactory.fillDefaults().grab(true, false).hint(SWT.DEFAULT, 52).applyTo(input);
        input.addListener(SWT.KeyDown, event -> {
            if ((event.keyCode == SWT.CR || event.keyCode == SWT.KEYPAD_CR) && (event.stateMask & SWT.SHIFT) == 0) {
                event.doit = false;
                sendInput();
            }
        });

        send = new Button(parent, SWT.PUSH);
        send.setText("Send");
        GridDataFactory.fillDefaults().align(SWT.FILL, SWT.FILL).applyTo(send);
        send.addListener(SWT.Selection, e -> {
            if (busy) {
                agent().cancel();
            } else {
                sendInput();
            }
        });

        IToolBarManager toolbar = getViewSite().getActionBars().getToolBarManager();
        Action newConversation = new Action("New Conversation") {
            @Override
            public void run() {
                newConversation();
            }
        };
        newConversation.setToolTipText("Forget the conversation and start a new one");
        newConversation.setImageDescriptor(QuestForgeUI.image("icons/next-turn.svg"));
        toolbar.add(newConversation);
    }

    private void sendInput() {
        String message = input.getText().trim();
        if (busy || message.isEmpty()) {
            return;
        }
        input.setText("");
        append("\n🎲 GM  ", PondColors.DUCK, SWT.BOLD);
        append(message + "\n", PondColors.FOAM, SWT.NORMAL);
        append("🦆 NPC  ", PondColors.MOSS, SWT.BOLD);
        setBusy(true);
        reply.setLength(0);
        replyStart = transcript.getCharCount();
        Display display = transcript.getDisplay();
        Job job = Job.create("Asking the NPC", (IProgressMonitor monitor) -> {
            agent().send(message, new NpcAgent.Listener() {
                @Override
                public void text(String delta) {
                    ui(display, () -> {
                        reply.append(delta);
                        transcript.append(delta);
                        scrollToEnd();
                    });
                }

                @Override
                public void note(String note) {
                    ui(display, () -> {
                        finishReply();
                        append((transcript.getCharCount() > 0 && !transcript.getText().endsWith("\n") ? "\n" : "")
                                + "   " + note + "\n", PondColors.FADED, SWT.ITALIC);
                        reply.setLength(0);
                        replyStart = transcript.getCharCount();
                    });
                }

                @Override
                public void done(String problem) {
                    ui(display, () -> {
                        finishReply();
                        if (problem != null) {
                            append((transcript.getText().endsWith("\n") ? "" : "\n") + "⚠️ " + problem + "\n",
                                    PondColors.DANGER, SWT.NORMAL);
                        } else if (!transcript.getText().endsWith("\n")) {
                            transcript.append("\n");
                        }
                        replyStart = -1;
                        setBusy(false);
                    });
                }
            });
            return Status.OK_STATUS;
        });
        job.setSystem(true);
        job.schedule();
    }

    /** Replaces the streamed Markdown with styled text. */
    private void finishReply() {
        if (replyStart < 0 || reply.isEmpty()) {
            return;
        }
        Color italic = PondColors.ITALIC;
        MarkdownLite.Styled styled = MarkdownLite.format(reply.toString(), replyStart, italic, PondColors.STRING);
        transcript.replaceTextRange(replyStart, reply.length(), styled.text());
        for (StyleRange range : styled.styles()) {
            transcript.setStyleRange(range);
        }
        reply.setLength(0);
        scrollToEnd();
    }

    /** Stops the current reply and forgets the conversation, without blocking the UI. */
    static void resetAgent() {
        NpcAgent agent = agent();
        agent.cancel();
        Job.create("Starting a new NPC conversation", (IProgressMonitor monitor) -> {
            agent.reset();
            return Status.OK_STATUS;
        }).schedule();
    }

    private void newConversation() {
        resetAgent();
        transcript.setText("");
        append(WELCOME, PondColors.MIST, SWT.ITALIC);
        input.setFocus();
    }

    /** Called by the New Conversation command. */
    public void startNewConversation() {
        newConversation();
    }

    private void setBusy(boolean value) {
        busy = value;
        send.setText(value ? "Stop" : "Send");
        send.getParent().layout(true);
    }

    private void append(String text, Color color, int style) {
        int start = transcript.getCharCount();
        transcript.append(text);
        StyleRange range = new StyleRange(start, text.length(), color, null, style & ~SWT.BOLD);
        if ((style & SWT.BOLD) != 0) {
            range.font = bold;
        }
        transcript.setStyleRange(range);
        scrollToEnd();
    }

    private void scrollToEnd() {
        transcript.setTopIndex(transcript.getLineCount() - 1);
    }

    private void ui(Display display, Runnable runnable) {
        if (!display.isDisposed()) {
            display.asyncExec(() -> {
                if (transcript != null && !transcript.isDisposed()) {
                    runnable.run();
                }
            });
        }
    }

    @Override
    public void setFocus() {
        input.setFocus();
    }
}
