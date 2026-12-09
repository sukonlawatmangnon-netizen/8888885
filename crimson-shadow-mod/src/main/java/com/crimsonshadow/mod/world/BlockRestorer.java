package com.crimsonshadow.mod.world;

import com.crimsonshadow.mod.CSConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * เก็บบล็อกเดิมก่อนบอสทำลาย/เผา แล้วคืนสภาพทีหลัง (บันทึกลงดิสก์ จึงไม่ค้างแม้เซิร์ฟเวอร์ปิดกลางการต่อสู้)
 * รวมถึง light block ชั่วคราว (คืนเป็นอากาศ)
 */
public class BlockRestorer extends SavedData {
    private static final String NAME = "crimsonshadow_restore";

    private static class Entry {
        BlockPos pos;
        BlockState original;
        BlockState replacement;
        long due;
    }

    private final List<Entry> entries = new ArrayList<>();

    public static BlockRestorer get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(BlockRestorer::load, BlockRestorer::new, NAME);
    }

    public static BlockRestorer load(CompoundTag tag) {
        BlockRestorer r = new BlockRestorer();
        ListTag list = tag.getList("e", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Entry e = new Entry();
            e.pos = new BlockPos(t.getInt("x"), t.getInt("y"), t.getInt("z"));
            e.original = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), t.getCompound("o"));
            e.replacement = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), t.getCompound("r"));
            e.due = t.getLong("d");
            r.entries.add(e);
        }
        return r;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Entry e : entries) {
            CompoundTag t = new CompoundTag();
            t.putInt("x", e.pos.getX());
            t.putInt("y", e.pos.getY());
            t.putInt("z", e.pos.getZ());
            t.put("o", NbtUtils.writeBlockState(e.original));
            t.put("r", NbtUtils.writeBlockState(e.replacement));
            t.putLong("d", e.due);
            list.add(t);
        }
        tag.put("e", list);
        return tag;
    }

    private Entry find(BlockPos pos) {
        for (Entry e : entries) {
            if (e.pos.equals(pos)) {
                return e;
            }
        }
        return null;
    }

    /** เปลี่ยนบล็อกชั่วคราว คืนค่า true ถ้าเปลี่ยนได้ */
    public boolean replace(ServerLevel level, BlockPos pos, BlockState replacement, long delayTicks, int maxHardness10) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        BlockState cur = level.getBlockState(pos);
        Entry ex = find(pos);
        if (ex != null) {
            ex.due = Math.max(ex.due, level.getGameTime() + delayTicks);
            return false;
        }
        if (cur.isAir() || cur.hasBlockEntity() || !cur.getFluidState().isEmpty() || cur.is(BlockTags.WITHER_IMMUNE) || cur.is(Blocks.LIGHT)) {
            return false;
        }
        float hard = cur.getDestroySpeed(level, pos);
        if (hard < 0 || hard * 10 > maxHardness10 || entries.size() >= CSConfig.MAX_BLOCK_CHANGES.get()) {
            return false;
        }
        Entry e = new Entry();
        e.pos = pos.immutable();
        e.original = cur;
        e.replacement = replacement;
        e.due = level.getGameTime() + delayTicks;
        entries.add(e);
        level.setBlock(pos, replacement, 3);
        setDirty();
        return true;
    }

    /** light block ชั่วคราว (เฉพาะที่เป็นอากาศ) */
    public void placeLight(ServerLevel level, BlockPos pos, int lightLevel, long delayTicks) {
        if (!CSConfig.LIGHT_BLOCKS.get() || !level.isLoaded(pos) || !level.getBlockState(pos).isAir() || find(pos) != null
                || entries.size() >= CSConfig.MAX_BLOCK_CHANGES.get()) {
            return;
        }
        BlockState light = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, lightLevel);
        Entry e = new Entry();
        e.pos = pos.immutable();
        e.original = Blocks.AIR.defaultBlockState();
        e.replacement = light;
        e.due = level.getGameTime() + delayTicks;
        entries.add(e);
        level.setBlock(pos, light, 3);
        setDirty();
    }

    public void tick(ServerLevel level) {
        if (entries.isEmpty() || level.getGameTime() % 4 != 0) {
            return;
        }
        long now = level.getGameTime();
        int budget = 160;
        Iterator<Entry> it = entries.iterator();
        while (it.hasNext() && budget > 0) {
            Entry e = it.next();
            if (e.due <= now && level.isLoaded(e.pos)) {
                restoreOne(level, e);
                it.remove();
                budget--;
                setDirty();
            }
        }
    }

    private void restoreOne(ServerLevel level, Entry e) {
        BlockState cur = level.getBlockState(e.pos);
        // คืนเฉพาะเมื่อบล็อกยังเป็นของที่เราใส่ไว้ (ถ้าผู้เล่นวางอย่างอื่นทับ ไม่แตะ)
        if (cur.getBlock() == e.replacement.getBlock()) {
            level.setBlock(e.pos, e.original, 3);
        }
    }

    /** ให้ทุกบล็อกครบกำหนดคืนสภาพทันที (ทยอยคืนทีละ tick) */
    public void restoreSoon(ServerLevel level) {
        long now = level.getGameTime();
        int i = 0;
        for (Entry e : entries) {
            e.due = Math.min(e.due, now + (i++ / 40));
        }
        setDirty();
    }

    /** คืนทั้งหมดทันที (ตอนปิดเซิร์ฟเวอร์) */
    public void restoreAllNow(ServerLevel level) {
        Iterator<Entry> it = entries.iterator();
        while (it.hasNext()) {
            Entry e = it.next();
            if (level.isLoaded(e.pos)) {
                restoreOne(level, e);
                it.remove();
            }
        }
        setDirty();
    }

    public int size() {
        return entries.size();
    }

    /** เลือกบล็อกทดแทนแบบ "แตก/ไหม้" */
    public static BlockState damagedVariant(BlockState s) {
        if (s.is(BlockTags.LEAVES) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.REPLACEABLE) || s.is(BlockTags.CROPS) || s.is(BlockTags.WOOL_CARPETS)
                || s.is(BlockTags.SNOW) || s.is(BlockTags.IMPERMEABLE) || s.is(BlockTags.SAPLINGS)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL)) {
            return Blocks.COARSE_DIRT.defaultBlockState();
        }
        if (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS)) {
            return Blocks.COAL_BLOCK.defaultBlockState();
        }
        return Blocks.BLACKSTONE.defaultBlockState();
    }
}
