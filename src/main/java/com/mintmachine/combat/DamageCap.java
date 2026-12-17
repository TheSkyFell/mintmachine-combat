package com.mintmachine.combat;

/**
 * Works out how to bring an item's attack damage down to its cap. The bonuses other code added on top of the
 * item's own modifiers (a Zanite sword's wear bonus, a fresh Skyjade sword's bonus) are trimmed first, the last one
 * added first; the item's own modifiers are only trimmed if that isn't enough. Nothing is taken below zero.
 */
final class DamageCap {
    private DamageCap() {
    }

    /**
     * @param amounts the attack damage modifiers that apply in the main hand, in the order the item has them
     * @param isDefault which of them are the item's own (default) modifiers
     * @param maxBonus the most they may add up to (the cap as the tooltip shows it, minus the player's base 1)
     * @return the new amounts; the same values as {@code amounts} when the total is already within the cap
     */
    static double[] trim(double[] amounts, boolean[] isDefault, double maxBonus) {
        double[] result = amounts.clone();
        double total = 0;
        for (double a : amounts) {
            total += a;
        }
        double excess = total - maxBonus;
        // Bonuses from other code first, then the item's own modifiers
        for (int pass = 0; pass < 2 && excess > 1e-9; pass++) {
            boolean ownModifiers = pass == 1;
            for (int i = result.length - 1; i >= 0 && excess > 1e-9; i--) {
                if (isDefault[i] != ownModifiers || result[i] <= 0) {
                    continue;
                }
                double cut = Math.min(result[i], excess);
                result[i] -= cut;
                excess -= cut;
            }
        }
        return result;
    }
}
