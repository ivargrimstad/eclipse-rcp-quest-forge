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

import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.errors.NoCredentialsException;
import com.anthropic.errors.OverloadedException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.RateLimitException;
import com.anthropic.errors.UnauthorizedException;

/** Turns API errors into something a game master can act on. */
final class AnthropicErrors {

    static final String SIGN_IN = "Sign in with `ant auth login` in a terminal, or use Quest → Set Anthropic API Key…, "
            + "or set the ANTHROPIC_API_KEY environment variable, then start a new conversation.";

    private AnthropicErrors() {
    }

    static String describe(RuntimeException e) {
        if (e instanceof NoCredentialsException) {
            return "Quest Forge has no Anthropic credentials yet. " + SIGN_IN;
        }
        if (e instanceof UnauthorizedException) {
            return "Anthropic did not accept the credentials. " + SIGN_IN;
        }
        if (e instanceof PermissionDeniedException) {
            return "This Anthropic account may not use " + NpcAgent.MODEL + ".";
        }
        if (e instanceof RateLimitException) {
            return "Too many requests right now. Wait a moment and try again.";
        }
        if (e instanceof OverloadedException) {
            return "Claude is busy right now. Try again in a moment.";
        }
        if (e instanceof AnthropicServiceException service) {
            NpcAgent.log("The Anthropic API returned an error", e);
            return "The Anthropic API returned an error (" + service.statusCode() + "): " + e.getMessage();
        }
        if (e instanceof AnthropicIoException) {
            return "Could not reach the Anthropic API. Check the internet connection.";
        }
        NpcAgent.log("The NPC agent failed", e);
        return "Something went wrong: " + e.getMessage();
    }
}
