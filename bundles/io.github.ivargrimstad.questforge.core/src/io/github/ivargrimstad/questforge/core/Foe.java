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
 * A kind of foe in an encounter, e.g. {@code 4x Rat Bandit (threat 1/4)}.
 *
 * @param threatText the threat as written, e.g. {@code 1/4}
 */
public record Foe(int count, String name, double threat, String threatText) {
}
