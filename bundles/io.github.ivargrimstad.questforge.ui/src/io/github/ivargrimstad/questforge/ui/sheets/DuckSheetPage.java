/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.sheets;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import org.eclipse.jface.dialogs.IMessageProvider;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.resource.FontDescriptor;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.resource.LocalResourceManager;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.forms.IManagedForm;
import org.eclipse.ui.forms.editor.FormPage;
import org.eclipse.ui.forms.widgets.FormToolkit;
import org.eclipse.ui.forms.widgets.ScrolledForm;
import org.eclipse.ui.forms.widgets.Section;

import io.github.ivargrimstad.questforge.core.Ability;
import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.ui.HpBar;
import io.github.ivargrimstad.questforge.ui.PondColors;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;

/** The character sheet form: identity, vitals, the six abilities, traits, inventory and notes. */
public class DuckSheetPage extends FormPage {

    public static final String ID = "io.github.ivargrimstad.questforge.ui.duckSheet.form";

    private final DuckSheetEditor editor;
    private ScrolledForm form;
    private FormToolkit toolkit;
    private Composite content;
    private LocalResourceManager resources;
    /** Set while the widgets are filled from the sheet, so that doesn't count as an edit. */
    private boolean refreshing;

    private Text portrait;
    private Text name;
    private Text species;
    private Text calling;
    private Label level;
    private Spinner hp;
    private Spinner maxHp;
    private HpBar hpBar;
    private Spinner initiative;
    private final Map<Ability, Spinner> scores = new EnumMap<>(Ability.class);
    private final Map<Ability, Label> modifiers = new EnumMap<>(Ability.class);
    private Text traits;
    private Text inventory;
    private Text notes;
    private final List<Control> editable = new ArrayList<>();

    public DuckSheetPage(DuckSheetEditor editor) {
        super(editor, ID, "🦆 Sheet");
        this.editor = editor;
    }

    @Override
    protected void createFormContent(IManagedForm managedForm) {
        form = managedForm.getForm();
        toolkit = managedForm.getToolkit();
        resources = new LocalResourceManager(JFaceResources.getResources(), form);
        Font base = form.getFont();
        Font big = resources.create(FontDescriptor.createFrom(base).setHeight(base.getFontData()[0].getHeight() + 14));
        Font title = resources.create(FontDescriptor.createFrom(base).setHeight(base.getFontData()[0].getHeight() + 6).setStyle(SWT.BOLD));
        Font bold = resources.create(FontDescriptor.createFrom(base).setStyle(SWT.BOLD));

        content = form.getBody();
        GridLayoutFactory.swtDefaults().numColumns(2).equalWidth(true).margins(16, 12).spacing(16, 12).applyTo(content);

        createHeader(content, big, title, bold);
        createVitals(content, bold);
        createAbilities(content, bold);
        createLists(content);
        createNotes(content);
        refresh();
    }

    private void createHeader(Composite parent, Font big, Font title, Font bold) {
        Composite header = toolkit.createComposite(parent);
        GridDataFactory.fillDefaults().grab(true, false).span(2, 1).applyTo(header);
        GridLayoutFactory.fillDefaults().numColumns(4).spacing(16, 4).applyTo(header);

        portrait = toolkit.createText(header, "", SWT.CENTER | SWT.BORDER);
        portrait.setFont(big);
        portrait.setTextLimit(4);
        portrait.setToolTipText("Portrait (emoji)");
        GridDataFactory.fillDefaults().align(SWT.BEGINNING, SWT.CENTER).hint(72, SWT.DEFAULT).applyTo(portrait);
        onText(portrait, (s, v) -> s.portrait = v);

        Composite identity = toolkit.createComposite(header);
        GridDataFactory.fillDefaults().grab(true, false).applyTo(identity);
        GridLayoutFactory.fillDefaults().numColumns(2).equalWidth(true).spacing(8, 4).applyTo(identity);
        name = toolkit.createText(identity, "", SWT.BORDER);
        name.setFont(title);
        name.setToolTipText("Name");
        GridDataFactory.fillDefaults().grab(true, false).span(2, 1).applyTo(name);
        PondColors.style(name, "qf-accent", PondColors.DUCK, null);
        onText(name, (s, v) -> s.name = v);
        species = toolkit.createText(identity, "", SWT.BORDER);
        species.setToolTipText("Species");
        species.setMessage("Species");
        GridDataFactory.fillDefaults().grab(true, false).applyTo(species);
        onText(species, (s, v) -> s.species = v);
        calling = toolkit.createText(identity, "", SWT.BORDER);
        calling.setToolTipText("Calling");
        calling.setMessage("Calling");
        GridDataFactory.fillDefaults().grab(true, false).applyTo(calling);
        onText(calling, (s, v) -> s.calling = v);

        Composite levelBox = toolkit.createComposite(header);
        GridLayoutFactory.fillDefaults().numColumns(3).spacing(6, 2).applyTo(levelBox);
        Label levelLabel = toolkit.createLabel(levelBox, "LEVEL");
        PondColors.style(levelLabel, "qf-muted", PondColors.MIST, null);
        GridDataFactory.fillDefaults().span(3, 1).align(SWT.CENTER, SWT.CENTER).applyTo(levelLabel);
        Button down = toolkit.createButton(levelBox, "−", SWT.PUSH);
        down.setToolTipText("Level down");
        down.addListener(SWT.Selection, e -> edit(s -> s.level = Math.max(1, s.level - 1)));
        level = toolkit.createLabel(levelBox, "1", SWT.CENTER);
        level.setFont(title);
        PondColors.style(level, "qf-accent", PondColors.DUCK, null);
        GridDataFactory.fillDefaults().hint(36, SWT.DEFAULT).align(SWT.CENTER, SWT.CENTER).applyTo(level);
        Button up = toolkit.createButton(levelBox, "+", SWT.PUSH);
        up.setToolTipText("Level up");
        up.addListener(SWT.Selection, e -> edit(s -> s.level = Math.min(20, s.level + 1)));
        editable.addAll(List.of(down, up));

        Button json = toolkit.createButton(header, "{ } JSON", SWT.PUSH);
        json.setToolTipText("Show the raw JSON");
        GridDataFactory.fillDefaults().align(SWT.END, SWT.CENTER).applyTo(json);
        json.addListener(SWT.Selection, e -> editor.showJson());
    }

    private Composite section(Composite parent, String title, int span) {
        Section section = toolkit.createSection(parent, Section.TITLE_BAR);
        section.setText(title);
        GridDataFactory.fillDefaults().grab(true, false).span(span, 1).applyTo(section);
        Composite client = toolkit.createComposite(section);
        section.setClient(client);
        return client;
    }

    private void createVitals(Composite parent, Font bold) {
        Composite vitals = section(parent, "❤️ Vitals", 2);
        GridLayoutFactory.fillDefaults().numColumns(8).spacing(8, 6).margins(4, 4).applyTo(vitals);

        toolkit.createLabel(vitals, "Hit points").setFont(bold);
        hp = spinner(vitals, 0, 999, (s, v) -> s.hp = v);
        toolkit.createLabel(vitals, "/");
        maxHp = spinner(vitals, 1, 999, (s, v) -> s.maxHp = v);
        hpBar = new HpBar(vitals);
        GridDataFactory.fillDefaults().grab(true, false).align(SWT.FILL, SWT.CENTER).hint(160, 12).applyTo(hpBar);

        Label initiativeLabel = toolkit.createLabel(vitals, "Initiative");
        initiativeLabel.setFont(bold);
        GridDataFactory.fillDefaults().indent(24, 0).align(SWT.BEGINNING, SWT.CENTER).applyTo(initiativeLabel);
        initiative = spinner(vitals, -10, 20, (s, v) -> s.initiativeBonus = v);
        rollButton(vitals, "Roll initiative", s -> "d20" + Dice.formatModifier(s.initiativeBonus),
                s -> s.name + " (initiative)");
    }

    private void createAbilities(Composite parent, Font bold) {
        Composite abilities = section(parent, "🎯 Abilities", 2);
        GridLayoutFactory.fillDefaults().numColumns(Ability.values().length).equalWidth(true).spacing(12, 4)
                .margins(4, 4).applyTo(abilities);
        for (Ability ability : Ability.values()) {
            Composite box = toolkit.createComposite(abilities, SWT.BORDER);
            box.setToolTipText(ability.hint());
            GridDataFactory.fillDefaults().grab(true, false).applyTo(box);
            GridLayoutFactory.fillDefaults().numColumns(2).margins(8, 6).spacing(4, 4).applyTo(box);
            Label label = toolkit.createLabel(box, ability.label().toUpperCase(java.util.Locale.ROOT), SWT.CENTER);
            label.setFont(bold);
            label.setToolTipText(ability.hint());
            PondColors.style(label, "qf-muted", PondColors.MIST, null);
            GridDataFactory.fillDefaults().span(2, 1).grab(true, false).applyTo(label);
            Label modifier = toolkit.createLabel(box, "+0", SWT.CENTER);
            modifier.setFont(resources.create(FontDescriptor.createFrom(bold).increaseHeight(8)));
            PondColors.style(modifier, "qf-accent", PondColors.DUCK, null);
            GridDataFactory.fillDefaults().span(2, 1).grab(true, false).applyTo(modifier);
            modifiers.put(ability, modifier);
            Spinner score = spinner(box, 1, 30, (s, v) -> s.abilities.put(ability.key(), v));
            score.setToolTipText(ability.label() + " score");
            scores.put(ability, score);
            rollButton(box, "Roll a " + ability.label() + " check",
                    s -> "d20" + Dice.formatModifier(Dice.modifierFor(s.score(ability))),
                    s -> s.name + " (" + ability.label() + ")");
        }
    }

    private void createLists(Composite parent) {
        traits = list(section(parent, "✨ Traits", 1), (s, v) -> s.traits = v);
        inventory = list(section(parent, "🎒 Inventory", 1), (s, v) -> s.inventory = v);
    }

    private void createNotes(Composite parent) {
        Composite client = section(parent, "📝 Notes", 2);
        GridLayoutFactory.fillDefaults().margins(4, 4).applyTo(client);
        notes = toolkit.createText(client, "", SWT.MULTI | SWT.WRAP | SWT.V_SCROLL | SWT.BORDER);
        GridDataFactory.fillDefaults().grab(true, false).hint(SWT.DEFAULT, 70).applyTo(notes);
        onText(notes, (s, v) -> s.notes = v.isEmpty() ? null : v);
    }

    private Text list(Composite client, java.util.function.BiConsumer<DuckSheet, List<String>> setter) {
        GridLayoutFactory.fillDefaults().margins(4, 4).applyTo(client);
        Text text = toolkit.createText(client, "", SWT.MULTI | SWT.WRAP | SWT.V_SCROLL | SWT.BORDER);
        text.setMessage("One per line");
        GridDataFactory.fillDefaults().grab(true, false).hint(SWT.DEFAULT, 90).applyTo(text);
        // While typing keep every line; when leaving the field drop the empty ones, like the Theia app
        text.addListener(SWT.Modify, e -> {
            if (!refreshing) {
                edit(s -> setter.accept(s, new ArrayList<>(Arrays.asList(text.getText().split("\\R", -1)))));
            }
        });
        text.addListener(SWT.FocusOut, e -> edit(s -> setter.accept(s, new ArrayList<>(
                Arrays.stream(text.getText().split("\\R")).map(String::trim).filter(line -> !line.isEmpty()).toList()))));
        editable.add(text);
        return text;
    }

    private void onText(Text text, java.util.function.BiConsumer<DuckSheet, String> setter) {
        text.addListener(SWT.Modify, e -> {
            if (!refreshing) {
                edit(s -> setter.accept(s, text.getText()));
            }
        });
        editable.add(text);
    }

    private Spinner spinner(Composite parent, int min, int max, java.util.function.ObjIntConsumer<DuckSheet> setter) {
        Spinner spinner = new Spinner(parent, SWT.BORDER);
        spinner.setValues(min, min, max, 0, 1, 5);
        toolkit.adapt(spinner);
        GridDataFactory.fillDefaults().align(SWT.BEGINNING, SWT.CENTER).applyTo(spinner);
        spinner.addListener(SWT.Modify, e -> {
            if (!refreshing) {
                edit(s -> setter.accept(s, spinner.getSelection()));
            }
        });
        editable.add(spinner);
        return spinner;
    }

    private void rollButton(Composite parent, String tooltip, Function<DuckSheet, String> notation,
            Function<DuckSheet, String> who) {
        Button button = toolkit.createButton(parent, "🎲", SWT.PUSH);
        button.setToolTipText(tooltip);
        GridDataFactory.fillDefaults().align(SWT.BEGINNING, SWT.CENTER).applyTo(button);
        button.addListener(SWT.Selection, e -> {
            DuckSheet sheet = editor.sheet();
            if (sheet != null) {
                QuestForgeUI.getDefault().diceLog().roll(notation.apply(sheet), who.apply(sheet));
            }
        });
        editable.add(button);
    }

    private void edit(Consumer<DuckSheet> change) {
        DuckSheet sheet = editor.sheet();
        if (sheet == null || refreshing) {
            return;
        }
        change.accept(sheet);
        updateDerived(sheet);
        editor.changed();
    }

    /** The labels that follow from other fields: level, modifiers and the HP bar. */
    private void updateDerived(DuckSheet sheet) {
        level.setText(String.valueOf(sheet.level));
        hpBar.setValue(sheet.hp, sheet.maxHp);
        for (Ability ability : Ability.values()) {
            modifiers.get(ability).setText(Dice.formatModifier(Dice.modifierFor(sheet.score(ability))));
        }
        content.layout(true, true);
    }

    /** Fills the form from the document, or shows why it can't. */
    void refresh() {
        if (form == null || form.isDisposed()) {
            return;
        }
        DuckSheet sheet = editor.sheet();
        boolean ok = sheet != null;
        editable.forEach(control -> control.setEnabled(ok));
        if (!ok) {
            form.setText("🦆💦 Ruffled feathers");
            form.setMessage(editor.error() + " Fix it on the JSON page.", IMessageProvider.ERROR);
            return;
        }
        form.setText(null);
        form.setMessage(null, IMessageProvider.NONE);
        refreshing = true;
        try {
            setText(portrait, sheet.portraitOrDefault());
            setText(name, sheet.name);
            setText(species, sheet.species);
            setText(calling, sheet.calling);
            setSpinner(hp, sheet.hp);
            setSpinner(maxHp, sheet.maxHp);
            setSpinner(initiative, sheet.initiativeBonus);
            for (Ability ability : Ability.values()) {
                setSpinner(scores.get(ability), sheet.score(ability));
            }
            if (!traits.isFocusControl()) {
                setText(traits, String.join("\n", sheet.traits));
            }
            if (!inventory.isFocusControl()) {
                setText(inventory, String.join("\n", sheet.inventory));
            }
            setText(notes, sheet.notes == null ? "" : sheet.notes);
            updateDerived(sheet);
        } finally {
            refreshing = false;
        }
        form.reflow(true);
    }

    private static void setText(Text text, String value) {
        if (!text.getText().equals(value)) {
            text.setText(value);
        }
    }

    private static void setSpinner(Spinner spinner, int value) {
        if (spinner.getSelection() != value) {
            spinner.setSelection(value);
        }
    }

    @Override
    public void setFocus() {
        if (name != null && !name.isDisposed()) {
            name.setFocus();
        }
    }
}
