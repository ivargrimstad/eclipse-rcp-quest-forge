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

/**
 * A parsed dice expression such as {@code 2d6+3}.
 *
 * @param text     the notation as written, without spaces, e.g. {@code 2d6+3}
 * @param count    the number of dice
 * @param sides    the number of sides, or {@link #QUACK} for the Quack Die
 * @param modifier the flat modifier added to the total
 */
public record DiceExpression(String text, int count, int sides, int modifier) {

    /** The {@link #sides} value of the Quack Die ({@code dQ}). */
    public static final int QUACK = -1;

    public boolean isQuack() {
        return sides == QUACK;
    }

    /** The sides as written in notation: a number or {@code Q}. */
    public String sidesText() {
        return isQuack() ? "Q" : Integer.toString(sides);
    }
}
