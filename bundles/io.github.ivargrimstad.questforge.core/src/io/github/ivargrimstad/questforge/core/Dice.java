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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Quest Forge dice engine.
 * <p>
 * Supports classic notation ({@code d20}, {@code 2d6+3}, {@code 4d8-1}, {@code d%}) and the infamous Quack Die
 * ({@code dQ}, {@code 3dQ}), a six-sided die with duck faces.
 */
public final class Dice {

    /** Matches dice notation anywhere in a line of text. */
    public static final Pattern DICE_PATTERN = Pattern.compile("\\b(\\d{0,2})d(\\d{1,3}|%|Q)(?:\\s*([+-])\\s*(\\d{1,3}))?(?!\\w)");

    public static final List<String> QUACK_FACES = List.of("Quack!", "Quack!", "Honk", "Splash", "Waddle", "Bread");

    public static final List<Integer> STANDARD_DICE = List.of(4, 6, 8, 10, 12, 20, 100);

    private Dice() {
    }

    public static Optional<DiceExpression> parse(String text) {
        if (text == null) {
            return Optional.empty();
        }
        Matcher matcher = DICE_PATTERN.matcher(text.trim());
        return matcher.find() ? Optional.of(toExpression(matcher)) : Optional.empty();
    }

    public static List<DiceMatch> find(String line) {
        List<DiceMatch> result = new ArrayList<>();
        Matcher matcher = DICE_PATTERN.matcher(line);
        while (matcher.find()) {
            result.add(new DiceMatch(toExpression(matcher), matcher.start(), matcher.end()));
        }
        return result;
    }

    private static DiceExpression toExpression(Matcher m) {
        int count = m.group(1).isEmpty() ? 1 : Math.max(1, Integer.parseInt(m.group(1)));
        String rawSides = m.group(2);
        int sides = switch (rawSides) {
            case "Q" -> DiceExpression.QUACK;
            case "%" -> 100;
            default -> Integer.parseInt(rawSides);
        };
        int modifier = m.group(4) == null ? 0 : Integer.parseInt(m.group(4)) * ("-".equals(m.group(3)) ? -1 : 1);
        return new DiceExpression(m.group().replaceAll("\\s+", ""), count, sides, modifier);
    }

    public static DiceRoll roll(DiceExpression expression) {
        return roll(expression, () -> ThreadLocalRandom.current().nextDouble());
    }

    public static DiceRoll roll(DiceExpression expression, DoubleSupplier random) {
        int faces = expression.isQuack() ? QUACK_FACES.size() : Math.max(1, expression.sides());
        List<Integer> rolls = new ArrayList<>(expression.count());
        for (int i = 0; i < expression.count(); i++) {
            rolls.add(1 + (int) Math.floor(random.getAsDouble() * faces));
        }
        if (expression.isQuack()) {
            List<String> quacks = rolls.stream().map(r -> QUACK_FACES.get(r - 1)).toList();
            int total = (int) quacks.stream().filter("Quack!"::equals).count();
            return new DiceRoll(expression, List.copyOf(rolls), total, total == rolls.size(), total == 0, quacks);
        }
        int total = rolls.stream().mapToInt(Integer::intValue).sum() + expression.modifier();
        boolean critical = faces > 1 && rolls.stream().allMatch(r -> r == faces);
        boolean fumble = faces > 1 && rolls.stream().allMatch(r -> r == 1);
        return new DiceRoll(expression, List.copyOf(rolls), total, critical, fumble, null);
    }

    public static Optional<DiceRoll> rollNotation(String notation) {
        return parse(notation).map(Dice::roll);
    }

    public static DiceStats stats(DiceExpression expression) {
        if (expression.isQuack()) {
            return new DiceStats(0, expression.count(), expression.count() / 3.0);
        }
        int count = expression.count();
        int sides = expression.sides();
        int modifier = expression.modifier();
        return new DiceStats(count + modifier, count * sides + modifier, count * (sides + 1) / 2.0 + modifier);
    }

    public static boolean isStandardDie(DiceExpression expression) {
        return expression.isQuack() || STANDARD_DICE.contains(expression.sides());
    }

    /** A one-line, log-friendly description of a roll. */
    public static String describe(DiceRoll result) {
        DiceExpression expression = result.expression();
        if (result.quacks() != null) {
            String verdict = result.critical() ? "  QUACKTACULAR!" : result.fumble() ? "  ...not a single quack." : "";
            return expression.text() + " → [" + String.join(", ", result.quacks()) + "] = " + result.total() + " quack"
                    + (result.total() == 1 ? "" : "s") + verdict;
        }
        int m = expression.modifier();
        String mod = m == 0 ? "" : m > 0 ? " + " + m : " - " + -m;
        String verdict = result.critical() ? "  QUACK! Critical!" : result.fumble() ? "  Splash... fumble." : "";
        String rolls = String.join(", ", result.rolls().stream().map(String::valueOf).toList());
        return expression.text() + " → [" + rolls + "]" + mod + " = " + result.total() + verdict;
    }

    /** Ability score to modifier, the classic way: 10-11 is +0. */
    public static int modifierFor(int score) {
        return Math.floorDiv(score - 10, 2);
    }

    public static String formatModifier(int mod) {
        return mod >= 0 ? "+" + mod : Integer.toString(mod);
    }
}
