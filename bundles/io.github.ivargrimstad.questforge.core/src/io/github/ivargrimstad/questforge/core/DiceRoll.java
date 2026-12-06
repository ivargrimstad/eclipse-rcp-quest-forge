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
 * The result of rolling a {@link DiceExpression}.
 *
 * @param expression what was rolled
 * @param rolls      the face of every die
 * @param total      the sum plus modifier, or the number of Quack! faces for the Quack Die
 * @param critical   all dice showed their highest face
 * @param fumble     all dice showed a 1
 * @param quacks     the faces of the Quack Die, or {@code null} for other dice
 */
public record DiceRoll(DiceExpression expression, List<Integer> rolls, int total, boolean critical, boolean fumble,
        List<String> quacks) {
}
