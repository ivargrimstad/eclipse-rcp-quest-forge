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

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.Optional;

import org.eclipse.equinox.security.storage.ISecurePreferences;
import org.eclipse.equinox.security.storage.SecurePreferencesFactory;
import org.eclipse.equinox.security.storage.StorageException;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;

/**
 * Where the Anthropic credentials come from. A key stored with <b>Quest → Set Anthropic API Key…</b> lives in the
 * Eclipse secure storage in {@code ~/.quest-forge/secure_storage}, encrypted with a password from the OS keychain where
 * available. Without one, the SDK's own lookup applies: a profile from
 * {@code ant auth login}, or the {@code ANTHROPIC_API_KEY} environment variable.
 */
public final class AnthropicCredentials {

    private static final String NODE = "io.github.ivargrimstad.questforge/anthropic";
    private static final File STORAGE = new File(System.getProperty("user.home"),
            ".quest-forge" + File.separator + "secure_storage");
    private static final String API_KEY = "apiKey";

    private AnthropicCredentials() {
    }

    public static Optional<String> storedApiKey() {
        try {
            String key = node().get(API_KEY, null);
            return key == null || key.isBlank() ? Optional.empty() : Optional.of(key);
        } catch (StorageException e) {
            NpcAgent.log("Could not read the Anthropic API key from the secure storage", e);
            return Optional.empty();
        }
    }

    /** Stores the key, or removes it when it is blank. */
    public static void storeApiKey(String key) throws StorageException, IOException {
        ISecurePreferences node = node();
        if (key == null || key.isBlank()) {
            node.remove(API_KEY);
        } else {
            node.put(API_KEY, key.trim(), true);
        }
        node.flush();
    }

    /** Quest Forge keeps its own secure storage in {@code ~/.quest-forge}, next to its other settings. */
    private static ISecurePreferences node() throws StorageException {
        try {
            ISecurePreferences root = SecurePreferencesFactory.open(STORAGE.toURI().toURL(), null);
            if (root == null) {
                throw new StorageException(StorageException.INTERNAL_ERROR, "The secure storage could not be opened");
            }
            return root.node(NODE);
        } catch (IOException e) {
            throw new StorageException(StorageException.INTERNAL_ERROR, e);
        }
    }

    /** A client with the stored key, or with whatever the environment provides. */
    public static AnthropicClient createClient() {
        AnthropicOkHttpClient.Builder builder = AnthropicOkHttpClient.builder().fromEnv()
                .timeout(Duration.ofMinutes(5));
        storedApiKey().ifPresent(builder::apiKey);
        return builder.build();
    }
}
