package com.mintmachine.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class CombatConfigTest {
    private final List<String> warnings = new ArrayList<>();

    private Map<String, CombatConfig.ItemSettings> parse(String json) {
        JsonObject o = JsonParser.parseString(json.replace('\'', '"')).getAsJsonObject();
        return CombatConfig.parse(o, (section, id) -> warnings.add(section + " " + id));
    }

    @Test
    void badArmorEntriesAreSkippedNotFatal() {
        Map<String, CombatConfig.ItemSettings> items = parse("{'armor': {"
                + "'a:text': ['a', 2], 'a:object': [3, {}], 'a:null': [3, 1, null], 'a:short': [3],"
                + "'a:good': [3, 1], 'a:knockback': [3, 1, 0.1]}}");
        assertFalse(items.containsKey("a:text"));
        assertFalse(items.containsKey("a:object"));
        assertFalse(items.containsKey("a:null"));
        assertFalse(items.containsKey("a:short"));
        assertEquals(3.0, items.get("a:good").armor());
        assertEquals(1.0, items.get("a:good").toughness());
        assertNull(items.get("a:good").knockbackResistance());
        assertEquals(0.1, items.get("a:knockback").knockbackResistance());
        assertEquals(List.of("armor a:text", "armor a:object", "armor a:null", "armor a:short"), warnings);
    }

    @Test
    void durabilityMustBeAWholeNumberOfUses() {
        Map<String, CombatConfig.ItemSettings> items = parse("{'durability': {"
                + "'d:half': 1.5, 'd:zero': 0, 'd:huge': 1e12, 'd:text': 'lots',"
                + "'d:good': 250, 'd:float_whole': 300.0, 'd:forever': 'Unbreakable'}}");
        assertFalse(items.containsKey("d:half"));
        assertFalse(items.containsKey("d:zero"));
        assertFalse(items.containsKey("d:huge"));
        assertFalse(items.containsKey("d:text"));
        assertEquals(250, items.get("d:good").durability());
        assertEquals(300, items.get("d:float_whole").durability());
        assertEquals(CombatConfig.UNBREAKABLE, items.get("d:forever").durability());
        assertEquals(4, warnings.size());
    }

    @Test
    void sectionsMergePerItem() {
        Map<String, CombatConfig.ItemSettings> items =
                parse("{'damage': {'x:y': 9}, 'armor': {'x:y': [2, 0]}, 'no_damage': ['x:y']}");
        CombatConfig.ItemSettings s = items.get("x:y");
        assertEquals(9.0, s.damage());
        assertEquals(2.0, s.armor());
        assertTrue(s.noDamage());
    }

    @Test
    void defaultsAllParse() {
        JsonObject defaults = CombatConfig.defaults();
        int entries = defaults.getAsJsonObject("damage").size() + defaults.getAsJsonObject("armor").size();
        Map<String, CombatConfig.ItemSettings> items = CombatConfig.parse(defaults, (section, id) -> warnings.add(id));
        assertEquals(List.of(), warnings);
        long withStats = items.values().stream().filter(s -> s.damage() != null || s.armor() != null).count();
        assertEquals(entries, withStats);
    }

    @Test
    void attackSpeedNeedsAPositiveNumberAndMergesWithDamage() {
        Map<String, CombatConfig.ItemSettings> items = parse("{'attack_speed': {"
                + "'s:good': 1.7, 's:zero': 0, 's:text': 'fast'}, 'damage': {'s:good': 9}}");
        CombatConfig.ItemSettings good = items.get("s:good");
        assertEquals(1.7, good.attackSpeed());
        assertEquals(9.0, good.damage());
        assertTrue(good.changesAttributes());
        assertFalse(items.containsKey("s:zero"));
        assertFalse(items.containsKey("s:text"));
        assertEquals(List.of("attack_speed s:zero", "attack_speed s:text"), warnings);
    }

    @Test
    void creatorSwordDefaults() {
        Map<String, CombatConfig.ItemSettings> items =
                CombatConfig.parse(CombatConfig.defaults(), (section, id) -> warnings.add(id));
        String[] ids = {"creator_sword", "netherite_creator_sword", "trial_creator_sword", "cny_creator_sword",
                "tidecrest_creator_sword"};
        double[] damage = {7, 8, 9, 9, 9};
        for (int i = 0; i < ids.length; i++) {
            CombatConfig.ItemSettings s = items.get("creatorsword:" + ids[i]);
            assertEquals(damage[i], s.damage(), ids[i]);
            assertEquals(1.7, s.attackSpeed(), ids[i]);
        }
    }

    @Test
    void maxDamageNeedsANumberOfAtLeastOne() {
        Map<String, CombatConfig.ItemSettings> items = parse("{'max_damage': {"
                + "'m:good': 8, 'm:text': 'eight', 'm:low': 0.5, 'm:list': [8]}, 'damage': {'m:good': 6}}");
        assertEquals(8.0, items.get("m:good").maxDamage());
        assertEquals(6.0, items.get("m:good").damage());
        assertFalse(items.containsKey("m:text"));
        assertFalse(items.containsKey("m:low"));
        assertFalse(items.containsKey("m:list"));
        assertEquals(List.of("max_damage m:text", "max_damage m:low", "max_damage m:list"), warnings);
    }
}
