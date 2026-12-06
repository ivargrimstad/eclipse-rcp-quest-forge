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

import org.eclipse.core.runtime.ILog;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.jface.resource.ImageRegistry;
import org.eclipse.swt.graphics.Image;
import org.eclipse.ui.plugin.AbstractUIPlugin;
import org.osgi.framework.BundleContext;

import io.github.ivargrimstad.questforge.ui.app.StatusItems;
import io.github.ivargrimstad.questforge.ui.campaign.CampaignService;
import io.github.ivargrimstad.questforge.ui.dice.DiceLog;
import io.github.ivargrimstad.questforge.ui.initiative.InitiativeTracker;
import io.github.ivargrimstad.questforge.ui.validator.EncounterValidator;

/**
 * The Quest Forge UI plug-in. It owns the services that every feature shares: the campaign, the Dice Log, the
 * initiative tracker and the encounter validator.
 */
public class QuestForgeUI extends AbstractUIPlugin {

    public static final String PLUGIN_ID = "io.github.ivargrimstad.questforge.ui";

    private static QuestForgeUI plugin;

    private CampaignService campaign;
    private DiceLog diceLog;
    private InitiativeTracker tracker;
    private EncounterValidator validator;
    private final StatusItems statusItems = new StatusItems();

    @Override
    public void start(BundleContext context) throws Exception {
        super.start(context);
        plugin = this;
    }

    @Override
    public void stop(BundleContext context) throws Exception {
        synchronized (this) {
            if (validator != null) {
                validator.dispose();
                validator = null;
            }
            if (campaign != null) {
                campaign.dispose();
                campaign = null;
            }
        }
        plugin = null;
        super.stop(context);
    }

    public static QuestForgeUI getDefault() {
        return plugin;
    }

    public synchronized CampaignService campaign() {
        if (campaign == null) {
            campaign = new CampaignService();
            campaign.start();
        }
        return campaign;
    }

    public synchronized DiceLog diceLog() {
        if (diceLog == null) {
            diceLog = new DiceLog(statusItems);
        }
        return diceLog;
    }

    public synchronized InitiativeTracker tracker() {
        if (tracker == null) {
            tracker = new InitiativeTracker(diceLog());
        }
        return tracker;
    }

    public synchronized EncounterValidator validator() {
        if (validator == null) {
            validator = new EncounterValidator(campaign());
            validator.start();
        }
        return validator;
    }

    /** The status bar items: the current turn and the last roll. */
    public StatusItems statusItems() {
        return statusItems;
    }

    public static ImageDescriptor image(String path) {
        return imageDescriptorFromPlugin(PLUGIN_ID, path);
    }

    /** A shared image from this plug-in, created once and disposed with the plug-in. */
    public static Image sharedImage(String path) {
        ImageRegistry registry = getDefault().getImageRegistry();
        Image image = registry.get(path);
        if (image == null) {
            registry.put(path, image(path));
            image = registry.get(path);
        }
        return image;
    }

    public static void log(String message, Throwable error) {
        ILog.of(QuestForgeUI.class).error(message, error);
    }

    public static void info(String message) {
        ILog.of(QuestForgeUI.class).info(message);
    }
}
