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
 * A problem found in a {@code .quest} file.
 *
 * @param line  0-based line
 * @param start 0-based start column
 * @param end   0-based end column (exclusive)
 * @param code  a short machine-readable code, e.g. {@code deadly-encounter}
 */
public record QuestDiagnostic(int line, int start, int end, Severity severity, String message, String code) {

    public enum Severity {
        ERROR, WARNING, INFO
    }
}
