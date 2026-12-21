package com.villagelife;

import com.google.common.collect.ImmutableSet;
import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import com.villagelife.entity.Fighter;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

@Mod(VillageLife.MODID)
public final class VillageLife {
    public static final String MODID = "villagelife";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, MODID);
    public static final DeferredRegister<VillagerProfession> PROFESSIONS = DeferredRegister.create(Registries.VILLAGER_PROFESSION, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);

    /** The Fighter: a village guard with a villager head and player-like arms. */
    public static final RegistryObject<EntityType<Fighter>> FIGHTER_ENTITY = ENTITIES.register("fighter",
            () -> EntityType.Builder.of(Fighter::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(ENTITIES.key("fighter")));

    // ------------------------------------------------------------------ workstations
    /** Miner's job block. */
    public static final RegistryObject<Block> MINING_TABLE = BLOCKS.register("mining_table", () -> new Block(
            BlockBehaviour.Properties.of().setId(BLOCKS.key("mining_table")).mapColor(MapColor.STONE).strength(2.5F).sound(SoundType.STONE)));
    /** Fighter's block: villagers near it sometimes become Fighters. */
    public static final RegistryObject<Block> WEAPON_RACK = BLOCKS.register("weapon_rack", () -> new Block(
            BlockBehaviour.Properties.of().setId(BLOCKS.key("weapon_rack")).mapColor(MapColor.WOOD).strength(2.5F).sound(SoundType.WOOD)));

    public static final RegistryObject<Item> MINING_TABLE_ITEM = ITEMS.register("mining_table",
            () -> new BlockItem(MINING_TABLE.get(), new Item.Properties().setId(ITEMS.key("mining_table"))));
    public static final RegistryObject<Item> WEAPON_RACK_ITEM = ITEMS.register("weapon_rack",
            () -> new BlockItem(WEAPON_RACK.get(), new Item.Properties().setId(ITEMS.key("weapon_rack"))));

    public static final RegistryObject<PoiType> MINER_POI = POI_TYPES.register("miner",
            () -> new PoiType(ImmutableSet.copyOf(MINING_TABLE.get().getStateDefinition().getPossibleStates()), 1, 1));
    public static final RegistryObject<PoiType> FIGHTER_POI = POI_TYPES.register("fighter",
            () -> new PoiType(ImmutableSet.copyOf(WEAPON_RACK.get().getStateDefinition().getPossibleStates()), 1, 1));

    // ------------------------------------------------------------------ professions
    public static final RegistryObject<VillagerProfession> MINER = PROFESSIONS.register("miner", () -> new VillagerProfession(
            Component.translatable("entity.villagelife.villager.miner"),
            holder -> holder.is(MINER_POI.getKey()), holder -> holder.is(MINER_POI.getKey()),
            ImmutableSet.of(), ImmutableSet.of(), SoundEvents.STONE_HIT,
            tradeLevels(Registries.TRADE_SET, "miner", 5)));
    public static final RegistryObject<VillagerProfession> FIGHTER = PROFESSIONS.register("fighter", () -> new VillagerProfession(
            Component.translatable("entity.villagelife.villager.fighter"),
            holder -> holder.is(FIGHTER_POI.getKey()), holder -> holder.is(FIGHTER_POI.getKey()),
            ImmutableSet.of(), ImmutableSet.of(), SoundEvents.ARMOR_EQUIP_IRON.value(),
            tradeLevels(Registries.TRADE_SET, "fighter", 0))); // old job: villagers that have it turn into Fighters

    /** Levels 1..n of a profession point to data/villagelife/trade_set/<name>/level_<n>.json */
    private static <T> Int2ObjectMap<ResourceKey<T>> tradeLevels(ResourceKey<? extends Registry<T>> registry, String name, int levels) {
        Int2ObjectMap<ResourceKey<T>> map = new Int2ObjectOpenHashMap<>();
        for (int level = 1; level <= levels; level++) {
            map.put(level, ResourceKey.create(registry, id(name + "/level_" + level)));
        }
        return map;
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public VillageLife(FMLJavaModLoadingContext context) {
        var modBusGroup = context.getModBusGroup();
        BLOCKS.register(modBusGroup);
        ITEMS.register(modBusGroup);
        POI_TYPES.register(modBusGroup);
        PROFESSIONS.register(modBusGroup);
        ENTITIES.register(modBusGroup);
        EntityAttributeCreationEvent.BUS.addListener(e -> e.put(FIGHTER_ENTITY.get(), Fighter.createAttributes().build()));
        EntityAttributeModificationEvent.BUS.addListener(VillageLife::addVillagerAttack);
        BuildCreativeModeTabContentsEvent.BUS.addListener(VillageLife::addCreative);
        VillagerJobs.register();
        ExtraBuildings.register();
    }

    /** (Kept from the first version, harmless.) */
    private static void addVillagerAttack(EntityAttributeModificationEvent event) {
        event.add(EntityTypes.VILLAGER, Attributes.ATTACK_DAMAGE, 1.0);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(MINING_TABLE_ITEM);
            event.accept(WEAPON_RACK_ITEM);
        }
    }
}
