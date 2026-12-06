/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.ui.initiative;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.eclipse.core.runtime.ListenerList;

import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.core.DiceExpression;
import io.github.ivargrimstad.questforge.core.DuckSheet;
import io.github.ivargrimstad.questforge.core.Foe;
import io.github.ivargrimstad.questforge.core.QuestModel;
import io.github.ivargrimstad.questforge.ui.QuestForgeUI;
import io.github.ivargrimstad.questforge.ui.dice.DiceLog;

/**
 * Holds the state of the current fight: combatants, round and whose turn it is. Used from the UI thread.
 */
public final class InitiativeTracker {

    /** One side of the fight. */
    public enum Kind {
        DUCK, FOE
    }

    /** A duck or foe in the fight. */
    public static final class Combatant {
        private final int id;
        private final String name;
        private final String emoji;
        private final Kind kind;
        private final int bonus;
        private final int maxHp;
        private Integer initiative;
        private int hp;

        Combatant(int id, String name, String emoji, Kind kind, int bonus, int hp, int maxHp) {
            this.id = id;
            this.name = name;
            this.emoji = emoji;
            this.kind = kind;
            this.bonus = bonus;
            this.hp = hp;
            this.maxHp = maxHp;
        }

        public int id() { return id; }
        public String name() { return name; }
        public String emoji() { return emoji; }
        public Kind kind() { return kind; }
        public int bonus() { return bonus; }
        public Integer initiative() { return initiative; }
        public int hp() { return hp; }
        public int maxHp() { return maxHp; }
        public boolean isOut() { return hp <= 0; }
    }

    private final DiceLog diceLog;
    private final ListenerList<Runnable> listeners = new ListenerList<>();
    private final List<Combatant> combatants = new ArrayList<>();
    private int nextId = 1;
    private int round;
    private int turn;
    private String encounterName;

    public InitiativeTracker(DiceLog diceLog) {
        this.diceLog = diceLog;
    }

    public void addListener(Runnable listener) {
        listeners.add(listener);
    }

    public void removeListener(Runnable listener) {
        listeners.remove(listener);
    }

    public List<Combatant> combatants() {
        return List.copyOf(combatants);
    }

    public int round() {
        return round;
    }

    public int turn() {
        return turn;
    }

    public String encounterName() {
        return encounterName;
    }

    /** Whose turn it is, once initiative has been rolled. */
    public Combatant active() {
        return round > 0 && turn < combatants.size() ? combatants.get(turn) : null;
    }

    private void changed() {
        for (Runnable listener : listeners) {
            try {
                listener.run();
            } catch (RuntimeException e) {
                QuestForgeUI.log("An initiative listener failed", e);
            }
        }
    }

    public void clear() {
        combatants.clear();
        round = 0;
        turn = 0;
        encounterName = null;
        changed();
    }

    public void addParty(List<DuckSheet> party) {
        for (DuckSheet duck : party) {
            boolean present = combatants.stream().anyMatch(c -> c.kind == Kind.DUCK && c.name.equals(duck.name));
            if (!present) {
                combatants.add(new Combatant(nextId++, duck.name, duck.portraitOrDefault(), Kind.DUCK,
                        duck.initiativeBonus, duck.hp, duck.maxHp));
            }
        }
        changed();
    }

    public void addFoes(List<Foe> foes) {
        for (Foe foe : foes) {
            for (int i = 1; i <= foe.count(); i++) {
                int maxHp = (int) Math.max(3, Math.round(foe.threat() * 10 + 3));
                String name = foe.count() > 1 ? foe.name() + " " + i : foe.name();
                combatants.add(new Combatant(nextId++, name, QuestModel.foeEmoji(foe.name()), Kind.FOE,
                        (int) Math.round(foe.threat()), maxHp, maxHp));
            }
        }
        changed();
    }

    public void startEncounter(String name, List<Foe> foes, List<DuckSheet> party) {
        clear();
        encounterName = name;
        addParty(party);
        addFoes(foes);
        rollInitiative();
    }

    public void rollInitiative() {
        if (combatants.isEmpty()) {
            return;
        }
        for (Combatant c : combatants) {
            c.initiative = Dice.roll(new DiceExpression("d20", 1, 20, c.bonus)).total();
        }
        // Ducks win ties: it's their pond.
        combatants.sort(Comparator.<Combatant> comparingInt(c -> -c.initiative)
                .thenComparing((a, b) -> a.kind == b.kind ? b.bonus - a.bonus : a.kind == Kind.DUCK ? -1 : 1));
        round = 1;
        turn = 0;
        String title = encounterName == null ? "" : " for \"" + encounterName + "\"";
        diceLog.note("⚔️  Initiative" + title + ": "
                + combatants.stream().map(c -> c.emoji + " " + c.name + " " + c.initiative).collect(Collectors.joining(" · ")));
        changed();
    }

    public void nextTurn() {
        if (combatants.isEmpty()) {
            return;
        }
        if (round == 0) {
            rollInitiative();
            return;
        }
        boolean standing = combatants.stream().anyMatch(c -> c.hp > 0);
        do {
            turn++;
            if (turn >= combatants.size()) {
                turn = 0;
                round++;
            }
        } while (standing && combatants.get(turn).hp <= 0);
        changed();
    }

    public void adjustHp(int id, int delta) {
        for (Combatant c : combatants) {
            if (c.id == id) {
                c.hp = Math.max(0, Math.min(c.maxHp, c.hp + delta));
                if (c.hp == 0) {
                    diceLog.note((c.kind == Kind.DUCK ? "🍞" : "💥") + " " + c.name + " is out of the fight!");
                }
                changed();
                return;
            }
        }
    }

    public void remove(int id) {
        for (int index = 0; index < combatants.size(); index++) {
            if (combatants.get(index).id == id) {
                combatants.remove(index);
                if (index < turn) {
                    turn--;
                }
                if (turn >= combatants.size()) {
                    turn = 0;
                }
                changed();
                return;
            }
        }
    }
}
