package com.mintmachine.combat;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

/**
 * Rebalances weapons and armor that outclass their place in the progression. The numbers live in
 * config/mintmachine_combat.json (see {@link CombatConfig} for the defaults and what each one means).
 *
 * Attack damage, armor, toughness and knockback resistance go through ItemAttributeModifierEvent: only the
 * item's own default modifiers (whatever ids its mod gave them) are replaced, so anything added on top by other
 * code is left alone, and tooltips and combat both see the new values. Durability goes through
 * ModifyDefaultComponentsEvent, which changes the item's default components once at startup. Damage caps
 * (max_damage) run last, after every other mod has added its bonuses, and trim those bonuses first.
 */
@Mod(CombatRebalance.MOD_ID)
public final class CombatRebalance {
    public static final String MOD_ID = "mintmachine_combat";
    static final Logger LOG = LogUtils.getLogger();

    private static CombatConfig config;
    /** Per-item settings, keyed by Item once registries are complete (built in common setup). */
    private static volatile Map<Item, CombatConfig.ItemSettings> byItem;

    public CombatRebalance(IEventBus modBus) {
        config = CombatConfig.load();
        modBus.addListener(CombatRebalance::onCommonSetup);
        modBus.addListener(CombatRebalance::onModifyDefaultComponents);
        NeoForge.EVENT_BUS.addListener(CombatRebalance::onItemAttributeModifiers);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CombatRebalance::onCapDamage);
    }

    private static void onCommonSetup(FMLCommonSetupEvent event) {
        Map<Item, CombatConfig.ItemSettings> map = new IdentityHashMap<>();
        config.items().forEach((id, settings) -> resolve(id).ifPresent(item -> map.put(item, settings)));
        byItem = map;
        LOG.info("[{}] Rebalancing {} of {} configured items", MOD_ID, map.size(), config.items().size());
    }

    /** The registered item with this id, if the id is valid and its mod is installed. */
    private static Optional<Item> resolve(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? Optional.empty() : BuiltInRegistries.ITEM.getOptional(rl);
    }

    private static CombatConfig.ItemSettings settingsFor(Item item) {
        Map<Item, CombatConfig.ItemSettings> map = byItem;
        if (map != null) {
            return map.get(item);
        }
        // Before common setup the map isn't built yet
        return config.items().get(BuiltInRegistries.ITEM.getKey(item).toString());
    }

    // Durability: each item's default max damage, set once at startup
    private static void onModifyDefaultComponents(ModifyDefaultComponentsEvent event) {
        config.items().forEach((id, settings) -> {
            Integer durability = settings.durability();
            if (durability == null) {
                return;
            }
            resolve(id).ifPresent(item -> {
                if (durability == CombatConfig.UNBREAKABLE) {
                    event.modify(item,
                            builder -> builder.remove(DataComponents.MAX_DAMAGE).remove(DataComponents.DAMAGE));
                } else {
                    event.modify(item, builder -> builder.set(DataComponents.MAX_DAMAGE, durability));
                }
            });
        });
    }

    /**
     * Fires whenever a stack's attribute modifiers are worked out (tooltips, equipping, combat), so it allocates
     * nothing for the many items that aren't configured.
     */
    private static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        CombatConfig.ItemSettings settings = settingsFor(event.getItemStack().getItem());
        if (settings == null || !settings.changesAttributes()) {
            return;
        }

        List<ItemAttributeModifiers.Entry> defaults = event.getDefaultModifiers().modifiers();
        // A copy, because the loop changes the event's list
        for (ItemAttributeModifiers.Entry entry : List.copyOf(event.getModifiers())) {
            AttributeModifier modifier = entry.modifier();
            // Only the item's own base modifiers (from its defaults), whatever ids its mod gave them; anything added
            // on top by other code is left alone
            if (modifier.operation() != AttributeModifier.Operation.ADD_VALUE || !isDefault(entry, defaults)) {
                continue;
            }

            Holder<Attribute> attribute = entry.attribute();
            String name = attribute.getRegisteredName();
            Double amount = null;
            if (name.contains("attack_damage")) {
                if (settings.noDamage()) {
                    event.removeModifier(attribute, modifier.id());
                    continue;
                }
                // Configured as the tooltip shows it: the player's base 1 plus the item's bonus
                if (settings.damage() != null) {
                    amount = settings.damage() - 1;
                }
            } else if (name.contains("attack_speed")) {
                if (settings.noDamage()) {
                    event.removeModifier(attribute, modifier.id());
                    continue;
                }
                // Configured as the tooltip shows it: the player's base 4 plus the item's modifier
                if (settings.attackSpeed() != null) {
                    amount = settings.attackSpeed() - 4;
                }
            } else if (settings.armor() != null && name.endsWith("generic.armor")) {
                amount = settings.armor();
            } else if (settings.toughness() != null && name.contains("armor_toughness")) {
                amount = settings.toughness();
            } else if (settings.knockbackResistance() != null && name.contains("knockback_resistance")) {
                amount = settings.knockbackResistance();
            }
            if (amount != null) {
                event.replaceModifier(attribute, new AttributeModifier(modifier.id(), amount, modifier.operation()),
                        entry.slot());
            }
        }
    }

    /**
     * Keeps an item's main-hand attack damage at or below its max_damage, whatever other mods added (a Zanite
     * sword's wear bonus, for one). Runs after every other listener; bonuses from other code are trimmed before the
     * item's own modifiers.
     */
    private static void onCapDamage(ItemAttributeModifierEvent event) {
        CombatConfig.ItemSettings settings = settingsFor(event.getItemStack().getItem());
        if (settings == null || settings.maxDamage() == null || settings.noDamage()) {
            return;
        }

        List<ItemAttributeModifiers.Entry> defaults = event.getDefaultModifiers().modifiers();
        List<ItemAttributeModifiers.Entry> damage = new ArrayList<>();
        for (ItemAttributeModifiers.Entry entry : event.getModifiers()) {
            if (entry.attribute().value() == Attributes.ATTACK_DAMAGE.value()
                    && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE
                    && entry.slot().test(EquipmentSlot.MAINHAND)) {
                damage.add(entry);
            }
        }
        if (damage.isEmpty()) {
            return;
        }

        double[] amounts = new double[damage.size()];
        boolean[] isDefault = new boolean[damage.size()];
        for (int i = 0; i < damage.size(); i++) {
            amounts[i] = damage.get(i).modifier().amount();
            isDefault[i] = isDefault(damage.get(i), defaults);
        }
        // The cap is configured as the tooltip shows it: the player's base 1 plus the item's bonus
        double[] trimmed = DamageCap.trim(amounts, isDefault, settings.maxDamage() - 1);
        for (int i = 0; i < trimmed.length; i++) {
            if (trimmed[i] == amounts[i]) {
                continue;
            }
            ItemAttributeModifiers.Entry entry = damage.get(i);
            AttributeModifier modifier = entry.modifier();
            if (trimmed[i] <= 0 && !isDefault[i]) {
                event.removeModifier(entry.attribute(), modifier.id());
            } else {
                event.replaceModifier(entry.attribute(),
                        new AttributeModifier(modifier.id(), trimmed[i], modifier.operation()), entry.slot());
            }
        }
    }

    /** Whether the item's default modifiers hold one with the same attribute and id as this entry. */
    private static boolean isDefault(ItemAttributeModifiers.Entry entry, List<ItemAttributeModifiers.Entry> defaults) {
        for (ItemAttributeModifiers.Entry d : defaults) {
            if (d.attribute().value() == entry.attribute().value() && d.modifier().id().equals(entry.modifier().id())) {
                return true;
            }
        }
        return false;
    }
}
