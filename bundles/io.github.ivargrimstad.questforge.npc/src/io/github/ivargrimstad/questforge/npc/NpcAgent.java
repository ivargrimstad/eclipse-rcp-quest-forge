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
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import org.eclipse.core.runtime.ILog;

import com.anthropic.client.AnthropicClient;
import com.anthropic.core.http.StreamResponse;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.helpers.BetaMessageAccumulator;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaCacheControlEphemeral;
import com.anthropic.models.beta.messages.BetaContentBlock;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaMessage;
import com.anthropic.models.beta.messages.BetaMessageParam;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaRawMessageStreamEvent;
import com.anthropic.models.beta.messages.BetaRefusalStopDetails;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaToolResultBlockParam;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.anthropic.models.beta.messages.MessageCreateParams;

/**
 * The NPC agent: role-plays any NPC of the campaign with Claude, using the {@link NpcTools} to read dossiers, look up
 * the party and roll dice. It runs the tool loop itself, streaming the reply as it is written.
 *
 * <p>Not thread-safe: send one message at a time, from a background thread.
 */
public final class NpcAgent {

    public static final String MODEL = "claude-opus-5-5";
    private static final long MAX_TOKENS = 16_000;
    private static final int MAX_STEPS = 10;
    /** How often a request is sent again when a streamed tool input couldn't be parsed at all. */
    private static final int MAX_STREAM_RETRIES = 2;

    /** What the chat shows while the agent works. Called from the agent's thread. */
    public interface Listener {
        /** A piece of the reply. */
        void text(String delta);

        /** A step the agent takes, e.g. reading a dossier. */
        void note(String note);

        /** The reply ended; {@code problem} explains why if it ended early. */
        void done(String problem);
    }

    private final Supplier<AnthropicClient> clientFactory;
    private final NpcTools tools;
    /** The conversation, only ever appended to (or cut back to a whole earlier turn). */
    private final List<BetaMessageParam> history = new ArrayList<>();
    private AnthropicClient client;
    private volatile StreamResponse<BetaRawMessageStreamEvent> currentStream;
    private volatile boolean cancelled;

    public NpcAgent(Supplier<AnthropicClient> clientFactory, NpcTools tools) {
        this.clientFactory = clientFactory;
        this.tools = tools;
    }

    /** Forgets the conversation. The client is rebuilt too, in case the credentials changed. */
    public synchronized void reset() {
        history.clear();
        if (client != null) {
            client.close();
            client = null;
        }
    }

    /** Stops the reply that is being written. */
    public void cancel() {
        cancelled = true;
        StreamResponse<BetaRawMessageStreamEvent> stream = currentStream;
        if (stream != null) {
            stream.close();
        }
    }

    /** The request without its messages: model, system prompt, tools and server-side fallbacks. */
    static MessageCreateParams.Builder baseParams() {
        MessageCreateParams.Builder builder = MessageCreateParams.builder()
                .model(MODEL)
                .maxTokens(MAX_TOKENS)
                .system(NpcPrompt.SYSTEM)
                // Prompt caching: the system prompt, the tools and the conversation so far are reused every turn
                .cacheControl(BetaCacheControlEphemeral.builder().build())
                // Medium is the default for this model; lower it for snappier replies at the table
                .outputConfig(BetaOutputConfig.builder().effort(BetaOutputConfig.Effort.MEDIUM).build())
                // If a safety classifier declines the request, retry it on the fallback model Anthropic recommends
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault();
        NpcTools.definitions().forEach(builder::addTool);
        return builder;
    }

    /** Sends the game master's message and streams the NPC's answer. Blocks until the answer is complete. */
    public synchronized void send(String message, Listener listener) {
        cancelled = false;
        int turnStart = history.size();
        history.add(BetaMessageParam.ofUser(message));
        try {
            if (client == null) {
                client = clientFactory.get();
            }
            for (int step = 0; step < MAX_STEPS; step++) {
                BetaMessage response = stream(listener);
                if (cancelled) {
                    rollback(turnStart);
                    listener.done("Stopped.");
                    return;
                }
                BetaStopReason stop = response.stopReason().orElse(BetaStopReason.END_TURN);
                List<BetaContentBlock> content = response.content();
                int boundary = lastFallback(content);
                List<BetaToolUseBlock> toolUses = content.subList(boundary + 1, content.size()).stream()
                        .flatMap(block -> block.toolUse().stream()).toList();

                if (BetaStopReason.REFUSAL.equals(stop)) {
                    rollback(turnStart);
                    listener.done(refusalMessage(response.stopDetails()));
                    return;
                }
                if (BetaStopReason.MAX_TOKENS.equals(stop) && !toolUses.isEmpty()) {
                    // The tool input may be cut off: never run it
                    rollback(turnStart);
                    listener.done("The answer got too long and was cut off. Try asking a shorter question.");
                    return;
                }
                history.add(BetaMessageParam.ofAssistantOfContentBlockParams(echo(content, boundary)));
                if (BetaStopReason.MAX_TOKENS.equals(stop)) {
                    listener.done("The answer got too long and was cut off.");
                    return;
                }
                if (BetaStopReason.TOOL_USE.equals(stop) && !toolUses.isEmpty()) {
                    history.add(BetaMessageParam.ofUserOfContentBlockParams(runTools(toolUses, listener)));
                    continue;
                }
                if (BetaStopReason.PAUSE_TURN.equals(stop)) {
                    continue;
                }
                listener.done(null);
                return;
            }
            listener.done("The NPC kept looking things up without answering. Try asking again.");
        } catch (RuntimeException e) {
            rollback(turnStart);
            if (cancelled) {
                listener.done("Stopped.");
            } else {
                listener.done(AnthropicErrors.describe(e));
            }
        } finally {
            currentStream = null;
        }
    }

    private BetaMessage stream(Listener listener) {
        MessageCreateParams params = baseParams().messages(List.copyOf(history)).build();
        for (int attempt = 0;; attempt++) {
            BetaMessageAccumulator accumulator = BetaMessageAccumulator.create();
            try (StreamResponse<BetaRawMessageStreamEvent> stream = client.beta().messages().createStreaming(params)) {
                currentStream = stream;
                stream.stream().forEach(event -> {
                    accumulator.accumulate(event);
                    event.contentBlockDelta().flatMap(delta -> delta.delta().text())
                            .ifPresent(text -> listener.text(text.text()));
                    event.contentBlockStart().flatMap(start -> start.contentBlock().fallback())
                            .ifPresent(fallback -> listener.note("🔁 Continuing with " + fallback.to().model()));
                });
                return accumulator.message();
            } catch (AnthropicInvalidDataException e) {
                // A streamed tool input that isn't JSON at all: there is no tool_use block to answer, so ask again
                if (attempt >= MAX_STREAM_RETRIES || cancelled) {
                    throw e;
                }
                listener.note("🔁 Trying that again");
            }
        }
    }

    private List<BetaContentBlockParam> runTools(List<BetaToolUseBlock> toolUses, Listener listener) {
        List<BetaContentBlockParam> results = new ArrayList<>();
        for (BetaToolUseBlock toolUse : toolUses) {
            Map<?, ?> input = parseInput(toolUse);
            listener.note(NpcTools.label(toolUse.name(), input));
            NpcTools.Result result;
            try {
                result = tools.run(toolUse.name(), input, String.valueOf(toolUse._input()));
            } catch (RuntimeException e) {
                log("The NPC tool " + toolUse.name() + " failed", e);
                result = new NpcTools.Result("The tool failed: " + e.getMessage(), true);
            }
            results.add(BetaContentBlockParam.ofToolResult(BetaToolResultBlockParam.builder()
                    .toolUseId(toolUse.id())
                    .content(result.content())
                    .isError(result.error())
                    .build()));
        }
        return results;
    }

    private static Map<?, ?> parseInput(BetaToolUseBlock toolUse) {
        try {
            Object value = toolUse._input().convert(Object.class);
            return value instanceof Map<?, ?> map ? map : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The index of the last {@code fallback} block, or -1. */
    static int lastFallback(List<BetaContentBlock> content) {
        for (int i = content.size() - 1; i >= 0; i--) {
            if (content.get(i).isFallback()) {
                return i;
            }
        }
        return -1;
    }

    /**
     * The blocks to send back as the assistant turn. After a fallback mid-answer, the declined model's thinking and
     * tool calls before the last {@code fallback} block are left out; its text, the fallback block itself (in place)
     * and everything after it are kept.
     */
    static List<BetaContentBlockParam> echo(List<BetaContentBlock> content, int boundary) {
        List<BetaContentBlockParam> blocks = new ArrayList<>();
        for (int i = 0; i < content.size(); i++) {
            BetaContentBlock block = content.get(i);
            if (i >= boundary || block.isText()) {
                blocks.add(block.toParam());
            }
        }
        return blocks;
    }

    private void rollback(int size) {
        while (history.size() > size) {
            history.remove(history.size() - 1);
        }
    }

    private static String refusalMessage(Optional<BetaRefusalStopDetails> details) {
        String explanation = details.flatMap(BetaRefusalStopDetails::explanation).orElse(null);
        return "The NPC won't answer that" + (explanation == null ? "." : ": " + explanation)
                + " Try rephrasing the question.";
    }

    static void log(String message, Throwable error) {
        ILog.of(NpcAgent.class).error(message, error);
    }
}
