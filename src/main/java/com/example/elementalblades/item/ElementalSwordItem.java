package com.example.elementalblades.item;

import com.example.elementalblades.util.Fx;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.ChatFormatting;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Базовый класс стихийного меча с несколькими скиллами.
 *
 * Управление: клавиши Z / X / C применяют скилл 1 / 2 / 3 (ПКМ не используется);
 * меню скиллов с кулдаунами рисуется слева снизу (см. client/ClientSkills).
 *
 * Время готовности каждого скилла хранится в NBT самого меча,
 * поэтому оно синхронизируется с клиентом без отдельных пакетов и у каждого меча своё.
 */
public abstract class ElementalSwordItem extends SwordItem {
    private static final String TAG_READY = "EbReady";

    private final int themeColor;
    private final int[] cooldowns;

    /**
     * @param themeColor RGB-цвет стихии (подсветка в меню и тултипах)
     * @param cooldowns  кулдаун каждого скилла в тиках; длина массива = число скиллов
     */
    protected ElementalSwordItem(Properties properties, int themeColor, int... cooldowns) {
        this(properties, 3, -2.4F, themeColor, cooldowns);
    }

    /** Вариант с другим уроном/скоростью атаки (например, у посоха). */
    protected ElementalSwordItem(Properties properties, int attackDamage, float attackSpeed,
                                 int themeColor, int[] cooldowns) {
        super(ModTiers.ELEMENTAL, attackDamage, attackSpeed, properties);
        this.themeColor = themeColor;
        this.cooldowns = cooldowns;
    }

    // ------------------------------------------------------------------ скиллы (реализуют мечи)

    /** Скилл 1 (Z). Вернуть false, если применить не удалось: кулдаун не включится. */
    protected abstract boolean primary(ServerLevel level, Player player);

    /** Скилл 2 (X). */
    protected abstract boolean secondary(ServerLevel level, Player player);

    /** Скилл 3 (C). */
    protected abstract boolean tertiary(ServerLevel level, Player player);

    /** Основные частицы стихии (кольцо, столб и вспышка при применении любого скилла). */
    protected ParticleOptions flareMain() {
        return ParticleTypes.CRIT;
    }

    /** Дополнительные частицы стихии (искры от оружия). */
    protected ParticleOptions flareAccent() {
        return ParticleTypes.POOF;
    }

    /** Пассивный эффект при ударе. */
    protected abstract void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker);

    /** Частицы вокруг меча, пока он в руке. */
    protected abstract void aura(ServerLevel level, Player player);

    /** Постоянный бонус, пока меч в основной руке (вызывается раз в секунду). */
    protected void heldPassive(ServerLevel level, Player player) {
    }

    // ------------------------------------------------------------------ данные о скиллах

    public int skillCount() {
        return cooldowns.length;
    }

    public int getSkillCooldown(int index) {
        return cooldowns[index];
    }

    public int getThemeColor() {
        return themeColor;
    }

    /** Ключ перевода названия скилла; описание лежит по ключу + ".desc". */
    public String skillNameKey(int index) {
        return getDescriptionId().replaceFirst("^item\\.", "skill.") + "." + index;
    }

    /** Сколько тиков осталось до готовности скилла (0 — готов). */
    public int cooldownLeft(ItemStack stack, int index, long now) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return 0;
        }
        long left = tag.getLong(TAG_READY + index) - now;
        if (left <= 0 || left > cooldowns[index]) { // второе условие — защита от сбитого времени мира
            return 0;
        }
        return (int) left;
    }

    // ------------------------------------------------------------------ применение

    /** Применить скилл index, если он готов. Вызывать только на сервере. */
    public boolean tryCast(ServerLevel level, ServerPlayer player, ItemStack stack, int index, InteractionHand hand) {
        if (index < 0 || index >= skillCount()) {
            return false;
        }
        if (cooldownLeft(stack, index, level.getGameTime()) > 0) {
            return false;
        }
        boolean used = switch (index) {
            case 0 -> primary(level, player);
            case 1 -> secondary(level, player);
            default -> tertiary(level, player);
        };
        if (!used) {
            return false;
        }
        flare(level, player);
        stack.getOrCreateTag().putLong(TAG_READY + index, level.getGameTime() + cooldowns[index]);
        stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
        return true;
    }

    /** Вспышка частиц при применении скилла: кольцо по земле, столб вокруг игрока и искры из оружия. */
    private void flare(ServerLevel level, Player player) {
        Vec3 feet = player.position();
        ParticleOptions main = flareMain();
        ParticleOptions accent = flareAccent();
        Fx.expandingRing(level, main, feet.add(0.0, 0.15, 0.0), 0.8, 4.5, 8, 14);
        Fx.column(level, main, feet, 2.2, 0.5, 16);
        Fx.burst(level, main, feet.add(0.0, 1.0, 0.0), 22, 0.35);
        Fx.burst(level, accent, Fx.handPos(player), 16, 0.25);
    }

    /** Нажатие клавиши скилла из пакета: применить скилл index. */
    public void handleKey(ServerLevel level, ServerPlayer player, ItemStack stack, int index) {
        if (tryCast(level, player, stack, index, InteractionHand.MAIN_HAND)) {
            player.swing(InteractionHand.MAIN_HAND, true);
        }
    }

    /** Смена NBT (кулдауны) не должна "переподнимать" меч в руке. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        boolean result = super.hurtEnemy(stack, target, attacker);
        if (attacker.level() instanceof ServerLevel server) {
            onHit(server, target, attacker);
            // лёгкий "отклик" удара: короткая тряска камеры рядом
            Fx.shake(server, target.position(), 4.0, 0.35F, 3);
        }
        return result;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (selected && level instanceof ServerLevel server && entity instanceof Player player) {
            if (player.tickCount % 4 == 0) {
                aura(server, player);
            }
            if (player.tickCount % 20 == 0) {
                heldPassive(server, player);
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        for (int i = 0; i < skillCount(); i++) {
            String key = skillNameKey(i);
            tooltip.add(Component.literal("[" + (i + 1) + "] ")
                    .append(Component.translatable(key))
                    .append(" — ")
                    .append(Component.translatable(key + ".desc"))
                    .withStyle(style -> style.withColor(themeColor)));
        }
        String id = getDescriptionId();
        tooltip.add(Component.translatable(id + ".tooltip.passive").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(id + ".tooltip.held").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.elementalblades.controls").withStyle(ChatFormatting.DARK_GRAY));
    }
}
