/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.campaign;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import io.github.ivargrimstad.questforge.core.DuckSheet;

/** Reads and writes {@code *.duck.json} files, formatted the way the Theia app writes them. */
public final class DuckSheetJson {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private DuckSheetJson() {
    }

    /** @throws JsonParseException if the text is not a duck sheet */
    public static DuckSheet read(String json) {
        DuckSheet sheet = GSON.fromJson(json, DuckSheet.class);
        if (sheet == null) {
            throw new JsonParseException("The file is empty.");
        }
        return sheet;
    }

    public static String write(DuckSheet sheet) {
        return GSON.toJson(sheet) + "\n";
    }
}
