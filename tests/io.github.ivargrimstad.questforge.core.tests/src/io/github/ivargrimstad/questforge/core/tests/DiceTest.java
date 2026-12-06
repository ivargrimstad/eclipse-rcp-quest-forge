/*******************************************************************************
 * Copyright (C) 2026 Ivar Grimstad and others.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v. 2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package io.github.ivargrimstad.questforge.core.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.ivargrimstad.questforge.core.Dice;
import io.github.ivargrimstad.questforge.core.DiceExpression;
import io.github.ivargrimstad.questforge.core.DiceMatch;
import io.github.ivargrimstad.questforge.core.DiceRoll;
import io.github.ivargrimstad.questforge.core.DiceStats;

class DiceTest {

    @Test
    void parsesClassicNotation() {
        DiceExpression e = Dice.parse("2d6+3").orElseThrow();
        assertEquals(new DiceExpression("2d6+3", 2, 6, 3), e);
        assertEquals(new DiceExpression("d20", 1, 20, 0), Dice.parse("d20").orElseThrow());
        assertEquals(new DiceExpression("4d8-1", 4, 8, -1), Dice.parse(" 4d8 - 1 ").orElseThrow());
        assertEquals(new DiceExpression("d%", 1, 100, 0), Dice.parse("d%").orElseThrow());
        assertEquals(new DiceExpression("3dQ", 3, DiceExpression.QUACK, 0), Dice.parse("3dQ").orElseThrow());
        assertTrue(Dice.parse("hello").isEmpty());
    }

    @Test
    void findsDiceInALine() {
        List<DiceMatch> found = Dice.find("Rat Bandit bite: d6+1. Turtle chomp: 2d8+2.");
        assertEquals(2, found.size());
        assertEquals("d6+1", found.get(0).expression().text());
        assertEquals(17, found.get(0).start());
        assertEquals(21, found.get(0).end());
        assertEquals("2d8+2", found.get(1).expression().text());
        assertTrue(Dice.find("Add20 and d20x").isEmpty());
    }

    @Test
    void rollsWithModifierAndDetectsCriticals() {
        DiceRoll max = Dice.roll(Dice.parse("2d6+3").orElseThrow(), () -> 0.99);
        assertEquals(List.of(6, 6), max.rolls());
        assertEquals(15, max.total());
        assertTrue(max.critical());
        assertFalse(max.fumble());
        assertEquals("2d6+3 → [6, 6] + 3 = 15  QUACK! Critical!", Dice.describe(max));

        DiceRoll min = Dice.roll(Dice.parse("d20-2").orElseThrow(), () -> 0.0);
        assertEquals(-1, min.total());
        assertTrue(min.fumble());
        assertEquals("d20-2 → [1] - 2 = -1  Splash... fumble.", Dice.describe(min));
    }

    @Test
    void rollsTheQuackDie() {
        DiceRoll quacks = Dice.roll(Dice.parse("3dQ").orElseThrow(), () -> 0.0);
        assertEquals(List.of("Quack!", "Quack!", "Quack!"), quacks.quacks());
        assertEquals(3, quacks.total());
        assertTrue(quacks.critical());
        assertEquals("3dQ → [Quack!, Quack!, Quack!] = 3 quacks  QUACKTACULAR!", Dice.describe(quacks));

        DiceRoll bread = Dice.roll(Dice.parse("dQ").orElseThrow(), () -> 0.99);
        assertEquals(0, bread.total());
        assertTrue(bread.fumble());
        assertEquals("dQ → [Bread] = 0 quacks  ...not a single quack.", Dice.describe(bread));
    }

    @Test
    void computesStats() {
        assertEquals(new DiceStats(5, 15, 10.0), Dice.stats(Dice.parse("2d6+3").orElseThrow()));
        assertEquals(new DiceStats(0, 3, 1.0), Dice.stats(Dice.parse("3dQ").orElseThrow()));
    }

    @Test
    void knowsStandardDice() {
        assertTrue(Dice.isStandardDie(Dice.parse("d20").orElseThrow()));
        assertTrue(Dice.isStandardDie(Dice.parse("dQ").orElseThrow()));
        assertFalse(Dice.isStandardDie(Dice.parse("d7").orElseThrow()));
    }

    @Test
    void convertsAbilityScoresToModifiers() {
        assertEquals(0, Dice.modifierFor(10));
        assertEquals(0, Dice.modifierFor(11));
        assertEquals(3, Dice.modifierFor(16));
        assertEquals(-1, Dice.modifierFor(8));
        assertEquals(-1, Dice.modifierFor(9));
        assertEquals("+3", Dice.formatModifier(3));
        assertEquals("-1", Dice.formatModifier(-1));
        assertEquals("+0", Dice.formatModifier(0));
    }

    @Test
    void rollNotationRejectsGarbage() {
        assertTrue(Dice.rollNotation("not dice").isEmpty());
        assertNull(Dice.rollNotation("d4").orElseThrow().quacks());
    }
}
