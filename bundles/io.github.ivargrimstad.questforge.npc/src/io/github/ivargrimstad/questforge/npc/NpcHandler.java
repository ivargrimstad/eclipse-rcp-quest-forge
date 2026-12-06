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

import java.io.IOException;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.equinox.security.storage.StorageException;
import org.eclipse.jface.dialogs.InputDialog;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.handlers.HandlerUtil;

/** Opens the NPC Chat, starts a new conversation or stores the API key. */
public class NpcHandler extends AbstractHandler {

    public static final String OPEN = "io.github.ivargrimstad.questforge.npc.open";
    public static final String NEW_CONVERSATION = "io.github.ivargrimstad.questforge.npc.newConversation";
    public static final String SET_API_KEY = "io.github.ivargrimstad.questforge.npc.setApiKey";

    @Override
    public Object execute(ExecutionEvent event) {
        switch (event.getCommand().getId()) {
            case OPEN -> NpcChatView.open();
            case NEW_CONVERSATION -> {
                NpcChatView view = NpcChatView.open();
                if (view != null) {
                    view.startNewConversation();
                }
            }
            case SET_API_KEY -> setApiKey(HandlerUtil.getActiveShell(event));
            default -> throw new IllegalArgumentException(event.getCommand().getId());
        }
        return null;
    }

    private static void setApiKey(Shell shell) {
        InputDialog dialog = new InputDialog(shell, "Anthropic API Key",
                "The NPC Chat uses Claude. The easiest way to connect is to run `ant auth login` in a terminal; "
                        + "no key needed.\n\nOr paste an API key from the Claude Console. It is kept in the secure "
                        + "storage. Leave the field empty to remove a stored key.",
                "", null) {
            @Override
            protected int getInputTextStyle() {
                return SWT.SINGLE | SWT.BORDER | SWT.PASSWORD;
            }

            @Override
            protected Control createDialogArea(Composite parent) {
                Control area = super.createDialogArea(parent);
                Text text = getText();
                text.setMessage(AnthropicCredentials.storedApiKey().isPresent() ? "A key is stored" : "sk-ant-…");
                return area;
            }
        };
        if (dialog.open() != Window.OK) {
            return;
        }
        try {
            AnthropicCredentials.storeApiKey(dialog.getValue());
            NpcChatView.resetAgent();
            MessageDialog.openInformation(shell, "Anthropic API Key", dialog.getValue().isBlank()
                    ? "The stored key was removed." : "The key is stored. The NPCs are ready to talk.");
        } catch (StorageException | IOException e) {
            NpcAgent.log("Could not store the API key", e);
            MessageDialog.openError(shell, "Anthropic API Key", "The key could not be stored: " + e.getMessage());
        }
    }
}
