package com.mintmachine.combat;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import org.junit.jupiter.api.Test;

class DamageCapTest {
    private static final double EPS = 1e-9;

    @Test
    void withinTheCapNothingChanges() {
        double[] amounts = {5, 2};
        assertArrayEquals(amounts, DamageCap.trim(amounts, new boolean[]{true, false}, 7), EPS);
        assertArrayEquals(amounts, DamageCap.trim(amounts, new boolean[]{true, false}, 9), EPS);
    }

    @Test
    void bonusesAreTrimmedBeforeTheItemsOwnModifier() {
        // A worn Zanite sword: its own 5 plus an 8 wear bonus, capped at 8 in the tooltip (7 bonus)
        assertArrayEquals(new double[]{5, 2}, DamageCap.trim(new double[]{5, 8}, new boolean[]{true, false}, 7), EPS);
        // The bonus listed first is still trimmed before the item's own
        assertArrayEquals(new double[]{0, 5}, DamageCap.trim(new double[]{3, 5}, new boolean[]{false, true}, 5), EPS);
    }

    @Test
    void theLastBonusGoesFirst() {
        assertArrayEquals(new double[]{5, 2, 0},
                DamageCap.trim(new double[]{5, 3, 4}, new boolean[]{true, false, false}, 7), EPS);
    }

    @Test
    void theItemsOwnModifierIsTrimmedWhenBonusesAreNotEnough() {
        assertArrayEquals(new double[]{6, 0}, DamageCap.trim(new double[]{10, 2}, new boolean[]{true, false}, 6), EPS);
    }

    @Test
    void nothingGoesBelowZero() {
        assertArrayEquals(new double[]{0, 0}, DamageCap.trim(new double[]{3, 2}, new boolean[]{true, false}, 0), EPS);
        // A negative bonus is left as it is
        assertArrayEquals(new double[]{4, -1}, DamageCap.trim(new double[]{6, -1}, new boolean[]{true, false}, 3), EPS);
    }
}
