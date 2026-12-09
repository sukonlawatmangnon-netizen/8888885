package com.crimsonshadow.mod;

import com.crimsonshadow.mod.entity.AfterimageEntity;
import com.crimsonshadow.mod.entity.ClawProjectileEntity;
import com.crimsonshadow.mod.entity.CrimsonShadowBoss;
import com.crimsonshadow.mod.entity.ShadowCloneEntity;
import com.crimsonshadow.mod.item.SummonSigilItem;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.Map;

public final class ModRegistry {
    public static final String ID = CrimsonShadowMod.MODID;
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, ID);
    public static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<EntityType<CrimsonShadowBoss>> BOSS = ENTITIES.register("crimson_shadow",
            () -> EntityType.Builder.<CrimsonShadowBoss>of(CrimsonShadowBoss::new, MobCategory.MONSTER)
                    .sized(2.6f, 6.0f).fireImmune().clientTrackingRange(10).updateInterval(1).build("crimson_shadow"));
    public static final RegistryObject<EntityType<ShadowCloneEntity>> CLONE = ENTITIES.register("shadow_clone",
            () -> EntityType.Builder.<ShadowCloneEntity>of(ShadowCloneEntity::new, MobCategory.MONSTER)
                    .sized(1.1f, 2.9f).fireImmune().clientTrackingRange(8).updateInterval(1).build("shadow_clone"));
    public static final RegistryObject<EntityType<AfterimageEntity>> AFTERIMAGE = ENTITIES.register("afterimage",
            () -> EntityType.Builder.<AfterimageEntity>of(AfterimageEntity::new, MobCategory.MISC)
                    .sized(0.6f, 0.6f).fireImmune().noSave().clientTrackingRange(10).updateInterval(1).build("afterimage"));
    public static final RegistryObject<EntityType<ClawProjectileEntity>> CLAW = ENTITIES.register("claw_projectile",
            () -> EntityType.Builder.<ClawProjectileEntity>of(ClawProjectileEntity::new, MobCategory.MISC)
                    .sized(0.9f, 0.9f).fireImmune().noSave().clientTrackingRange(10).updateInterval(1).build("claw_projectile"));

    public static final RegistryObject<Item> SPAWN_EGG = ITEMS.register("crimson_shadow_spawn_egg",
            () -> new ForgeSpawnEggItem(BOSS, 0x2a0a10, 0xd6a834, new Item.Properties()));
    public static final RegistryObject<Item> SIGIL = ITEMS.register("shadow_sigil",
            () -> new SummonSigilItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    public static final RegistryObject<Item> CRYSTAL = ITEMS.register("shadow_crystal",
            () -> new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));

    public static final Map<String, RegistryObject<SoundEvent>> SOUND_MAP = new HashMap<>();

    static {
        for (String n : Sfx.NAMES) {
            for (String s : Sfx.SUFFIX) {
                String id = n + s;
                SOUND_MAP.put(id, SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(ID, id))));
            }
        }
    }

    public static final RegistryObject<SimpleParticleType> P_CUBE = PARTICLES.register("crimson_cube", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> P_GOLD = PARTICLES.register("gold_spark", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> P_SMOKE = PARTICLES.register("red_smoke", () -> new SimpleParticleType(false));
    public static final RegistryObject<SimpleParticleType> P_RUBBLE = PARTICLES.register("rubble", () -> new SimpleParticleType(false));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.crimsonshadow"))
                    .icon(() -> new ItemStack(SIGIL.get()))
                    .displayItems((params, out) -> {
                        out.accept(SPAWN_EGG.get());
                        out.accept(SIGIL.get());
                        out.accept(CRYSTAL.get());
                    }).build());

    private ModRegistry() {
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        PARTICLES.register(bus);
        TABS.register(bus);
    }
}
