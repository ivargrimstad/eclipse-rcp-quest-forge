/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.core;

import java.util.List;

/**
 * An encounter in a {@code .quest} file.
 *
 * @param line     0-based line of the {@code ## Encounter:} heading
 * @param foesLine 0-based line of the {@code foes:} entry, or -1
 */
public record Encounter(String name, int line, int foesLine, List<Foe> foes) {
}
