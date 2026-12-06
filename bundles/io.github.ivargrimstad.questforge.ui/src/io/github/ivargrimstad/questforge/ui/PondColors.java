/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui;

import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Widget;

/** The "Pond at Dusk" palette: deep water, reed greens and duck-yellow highlights. */
public final class PondColors {

    public static final Color DEEP = new Color(0x0b, 0x1c, 0x21);
    public static final Color WATER = new Color(0x10, 0x26, 0x2c);
    public static final Color SHALLOWS = new Color(0x16, 0x34, 0x3b);
    public static final Color REEDS = new Color(0x1d, 0x43, 0x4b);
    public static final Color MIST = new Color(0x9f, 0xb9, 0xb4);
    public static final Color FOAM = new Color(0xe6, 0xef, 0xe9);
    public static final Color DUCK = new Color(0xf6, 0xc3, 0x44);
    public static final Color BEAK = new Color(0xf0, 0x8a, 0x24);
    public static final Color LILY = new Color(0xe9, 0x8c, 0xa8);
    public static final Color MOSS = new Color(0x86, 0xc0, 0x6c);
    public static final Color SKY = new Color(0x7c, 0xc4, 0xe4);
    public static final Color DANGER = new Color(0xff, 0x6b, 0x5b);
    public static final Color HEADING_PUNCT = new Color(0x7a, 0x5f, 0x1c);
    public static final Color ENCOUNTER_NAME = new Color(0xff, 0x9c, 0x8f);
    public static final Color FOE = new Color(0xff, 0xb3, 0xa8);
    public static final Color ITALIC = new Color(0xcf, 0xe0, 0xd9);
    public static final Color STRING = new Color(0xd9, 0xe8, 0xa5);
    public static final Color FADED = new Color(0x5f, 0x82, 0x7b);
    public static final Color DUCK_INK = new Color(0x2a, 0x1d, 0x00);

    /** The data key the Eclipse CSS engine reads a widget's CSS class from. */
    private static final String CSS_CLASS_KEY = "org.eclipse.e4.ui.css.CssClassName";

    private PondColors() {
    }

    /**
     * Gives a widget a CSS class from the theme (see {@code css/pond.css}) and the matching colors, so it looks the
     * same whether or not the theme engine restyles it.
     */
    public static <T extends Widget> T style(T widget, String cssClass, Color foreground, Color background) {
        widget.setData(CSS_CLASS_KEY, cssClass);
        if (widget instanceof Control control) {
            if (foreground != null) {
                control.setForeground(foreground);
            }
            if (background != null) {
                control.setBackground(background);
            }
        }
        return widget;
    }
}
