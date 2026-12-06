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

import org.eclipse.core.resources.IFile;

import io.github.ivargrimstad.questforge.core.DuckSheet;

/** A duck in the party: its sheet and the {@code party/*.duck.json} file it comes from. */
public record PartyMember(IFile file, DuckSheet sheet) {
}
