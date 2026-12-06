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

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;

/** A hit point bar: green when healthy, orange when hurt, red when critical. */
public class HpBar extends Canvas {

    private int hp;
    private int maxHp = 1;

    public HpBar(Composite parent) {
        super(parent, SWT.DOUBLE_BUFFERED);
        addPaintListener(e -> {
            Rectangle area = getClientArea();
            int height = Math.min(6, area.height);
            int y = (area.height - height) / 2;
            e.gc.setAntialias(SWT.ON);
            e.gc.setBackground(getParent().getBackground());
            e.gc.fillRectangle(area);
            e.gc.setBackground(PondColors.DEEP);
            e.gc.fillRoundRectangle(0, y, area.width, height, height, height);
            int pct = percent();
            int width = Math.round(area.width * Math.min(100, pct) / 100f);
            if (width > 0) {
                e.gc.setBackground(colorFor(pct));
                e.gc.fillRoundRectangle(0, y, width, height, height, height);
            }
        });
    }

    public void setValue(int hp, int maxHp) {
        this.hp = hp;
        this.maxHp = maxHp;
        setToolTipText(hp + "/" + maxHp + " HP");
        redraw();
    }

    public int percent() {
        return Math.round(100f * hp / Math.max(1, maxHp));
    }

    public static Color colorFor(int percent) {
        return percent > 60 ? PondColors.MOSS : percent > 25 ? PondColors.BEAK : PondColors.DANGER;
    }

    @Override
    public Point computeSize(int wHint, int hHint, boolean changed) {
        return new Point(wHint == SWT.DEFAULT ? 80 : wHint, hHint == SWT.DEFAULT ? 12 : hHint);
    }
}
