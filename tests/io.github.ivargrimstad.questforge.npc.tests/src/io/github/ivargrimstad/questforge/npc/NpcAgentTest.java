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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.core.ObjectMappers;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaContentBlock;
import com.anthropic.models.beta.messages.BetaContentBlockParam;
import com.anthropic.models.beta.messages.BetaFallbackBlock;
import com.anthropic.models.beta.messages.BetaFallbackInfo;
import com.anthropic.models.beta.messages.BetaFallbackRefusalTrigger;
import com.anthropic.models.beta.messages.BetaMessageParam;
import com.anthropic.models.beta.messages.BetaTextBlock;
import com.anthropic.models.beta.messages.BetaThinkingBlock;
import com.anthropic.models.beta.messages.BetaToolUseBlock;
import com.anthropic.models.beta.messages.MessageCreateParams;

/**
 * Checks the request the agent sends and its handling of fallbacks, without calling the API. Running these in OSGi
 * also proves that the wrapped SDK and its dependencies (Kotlin, Jackson, OkHttp) wire up.
 */
class NpcAgentTest {

    @Test
    void buildsTheRequest() throws Exception {
        MessageCreateParams params = NpcAgent.baseParams().messages(List.of(BetaMessageParam.ofUser("Grimble, where were you?"))).build();
        assertEquals("claude-opus-5-5", params.model().asString());
        assertTrue(params.betas().orElseThrow().contains(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01));
        assertTrue(params.fallbacks().isPresent());
        assertEquals(4, params.tools().orElseThrow().size());
        params.tools().orElseThrow().forEach(tool -> assertTrue(tool.betaTool().orElseThrow().eagerInputStreaming().orElse(false)));

        String json = ObjectMappers.jsonMapper().writeValueAsString(params._body());
        assertTrue(json.contains("\"fallbacks\":\"default\""), json);
        assertTrue(json.contains("\"eager_input_streaming\":true"), json);
        assertTrue(json.contains("\"name\":\"questforge_rollDice\""), json);
        assertTrue(json.contains("\"required\":[\"notation\"]"), json);
        assertTrue(json.contains("\"effort\":\"medium\""), json);
        assertTrue(json.contains("\"cache_control\":{\"type\":\"ephemeral\"}"), json);
    }

    @Test
    void buildsAClientWithoutCallingTheApi() {
        AnthropicClient client = AnthropicOkHttpClient.builder().apiKey("sk-ant-test-not-a-real-key").build();
        try {
            assertTrue(client.beta() != null);
        } finally {
            client.close();
        }
    }

    private static BetaContentBlock text(String text) {
        return BetaContentBlock.ofText(BetaTextBlock.builder().text(text).citations(List.of()).build());
    }

    private static BetaContentBlock thinking() {
        return BetaContentBlock.ofThinking(BetaThinkingBlock.builder().thinking("hmm").signature("sig").build());
    }

    private static BetaContentBlock toolUse(String id) {
        return BetaContentBlock.ofToolUse(BetaToolUseBlock.builder().id(id).name(NpcTools.LIST_NPCS)
                .input(JsonValue.from(Map.of())).build());
    }

    private static BetaContentBlock fallback() {
        return BetaContentBlock.ofFallback(BetaFallbackBlock.builder()
                .from(BetaFallbackInfo.builder().model("claude-opus-5-5").build())
                .to(BetaFallbackInfo.builder().model("claude-opus-5").build())
                .trigger(BetaFallbackRefusalTrigger.builder().category(BetaFallbackRefusalTrigger.Category.CYBER).build())
                .build());
    }

    private static String kinds(List<BetaContentBlockParam> blocks) {
        return String.join(",", blocks.stream().map(b -> b.isText() ? "text" : b.isThinking() ? "thinking"
                : b.isToolUse() ? "tool_use" : b.isFallback() ? "fallback" : "other").toList());
    }

    @Test
    void echoesEverythingWithoutAFallback() {
        List<BetaContentBlock> content = List.of(thinking(), text("Quack."), toolUse("t1"));
        assertEquals(-1, NpcAgent.lastFallback(content));
        assertEquals("thinking,text,tool_use", kinds(NpcAgent.echo(content, -1)));
    }

    @Test
    void dropsTheDeclinedModelsThinkingAndToolCalls() {
        List<BetaContentBlock> content = List.of(thinking(), text("Well…"), toolUse("t1"), fallback(), thinking(),
                text("Quack!"), toolUse("t2"));
        int boundary = NpcAgent.lastFallback(content);
        assertEquals(3, boundary);
        assertEquals("text,fallback,thinking,text,tool_use", kinds(NpcAgent.echo(content, boundary)));
    }
}
