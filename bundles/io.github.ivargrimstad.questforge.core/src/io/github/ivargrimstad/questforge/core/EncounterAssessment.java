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

/** The outcome of {@link QuestModel#assessEncounter}: summed foe threat against party power. */
public record EncounterAssessment(Difficulty difficulty, double threat, int partyPower, double ratio) {
}
