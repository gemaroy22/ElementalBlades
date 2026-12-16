package com.example.elementalblades.item;

import com.example.elementalblades.ElementalBlades;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, ElementalBlades.MODID);

    // --- Ядра стихий (промежуточные предметы для крафта мечей) ---
    public static final RegistryObject<Item> FIRE_CORE = core("fire_core");
    public static final RegistryObject<Item> WATER_CORE = core("water_core");
    public static final RegistryObject<Item> STORM_CORE = core("storm_core");
    public static final RegistryObject<Item> DARK_CORE = core("dark_core");
    public static final RegistryObject<Item> SAND_CORE = core("sand_core");
    public static final RegistryObject<Item> NATURE_CORE = core("nature_core");
    public static final RegistryObject<Item> MAGMA_CORE = core("magma_core");

    // --- Мечи ---
    public static final RegistryObject<Item> FIRE_SWORD = ITEMS.register("fire_sword",
            () -> new FireSwordItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> WATER_SWORD = ITEMS.register("water_sword",
            () -> new WaterSwordItem(new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> STORM_SWORD = ITEMS.register("storm_sword",
            () -> new StormSwordItem(new Item.Properties().rarity(Rarity.EPIC)));
    public static final RegistryObject<Item> DARK_SWORD = ITEMS.register("dark_sword",
            () -> new DarkSwordItem(new Item.Properties().rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> SAND_SWORD = ITEMS.register("sand_sword",
            () -> new SandSwordItem(new Item.Properties().rarity(Rarity.EPIC)));

    // --- Посох (не меч, но использует ту же систему скиллов Z / X / C)
    public static final RegistryObject<Item> NATURE_STAFF = ITEMS.register("nature_staff",
            () -> new NatureStaffItem(new Item.Properties().rarity(Rarity.EPIC)));

    // --- Булава (тяжёлое оружие с той же системой скиллов Z / X / C)
    public static final RegistryObject<Item> MAGMA_MACE = ITEMS.register("magma_mace",
            () -> new MagmaMaceItem(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    private static RegistryObject<Item> core(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().rarity(Rarity.RARE)));
    }

    private ModItems() {
    }
}
