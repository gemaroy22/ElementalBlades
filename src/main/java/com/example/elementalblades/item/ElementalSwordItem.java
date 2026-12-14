package com.example.elementalblades.item;

import com.example.elementalblades.util.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Базовый класс стихийного меча.
 * ПКМ — первое умение, Shift+ПКМ — второе, удар (ЛКМ) — пассивный эффект,
 * пока меч в руке — аура из частиц и постоянный бонус (эффект зелья).
 */
public abstract class ElementalSwordItem extends SwordItem {
    private final int primaryCooldown;
    private final int secondaryCooldown;
    private final ChatFormatting color;

    protected ElementalSwordItem(Properties properties, int primaryCooldown, int secondaryCooldown, ChatFormatting color) {
        super(ModTiers.ELEMENTAL, 3, -2.4F, properties);
        this.primaryCooldown = primaryCooldown;
        this.secondaryCooldown = secondaryCooldown;
        this.color = color;
    }

    /** ПКМ. Вернуть false, если умение не удалось использовать (кулдаун не включится). */
    protected abstract boolean primary(ServerLevel level, Player player);

    /** Shift + ПКМ. */
    protected abstract boolean secondary(ServerLevel level, Player player);

    /** Пассивный эффект при ударе. */
    protected abstract void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker);

    /** Частицы вокруг меча, пока он в руке. */
    protected abstract void aura(ServerLevel level, Player player);

    /** Постоянный бонус, пока меч в основной руке (вызывается раз в секунду). */
    protected void heldPassive(ServerLevel level, Player player) {
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        if (level instanceof ServerLevel server) {
            boolean sneaking = player.isShiftKeyDown();
            boolean used = sneaking ? secondary(server, player) : primary(server, player);
            if (!used) {
                return InteractionResultHolder.fail(stack);
            }
            player.getCooldowns().addCooldown(this, sneaking ? secondaryCooldown : primaryCooldown);
            stack.hurtAndBreak(2, player, p -> p.broadcastBreakEvent(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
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
        String key = getDescriptionId();
        tooltip.add(Component.translatable(key + ".tooltip.primary").withStyle(color));
        tooltip.add(Component.translatable(key + ".tooltip.secondary").withStyle(color));
        tooltip.add(Component.translatable(key + ".tooltip.passive").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(key + ".tooltip.held").withStyle(ChatFormatting.DARK_GRAY));
    }
}
