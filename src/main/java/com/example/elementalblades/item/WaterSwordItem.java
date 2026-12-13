package com.example.elementalblades.item;

import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Меч Воды: ПКМ — Приливный рывок, Shift+ПКМ — Целебный прилив. */
public class WaterSwordItem extends ElementalSwordItem {
    public WaterSwordItem(Properties properties) {
        super(properties, 60, 260, ChatFormatting.AQUA);
    }

    /** Приливный рывок: бросок вперёд, сбивающий врагов на пути. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        Vec3 look = player.getLookAngle();
        Fx.launch(player, new Vec3(look.x * 1.7, look.y * 0.8 + 0.15, look.z * 1.7));
        player.fallDistance = 0.0F;
        player.clearFire();
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20, 1));

        Fx.sound(level, player.position(), SoundEvents.TRIDENT_RIPTIDE_1, 1.0F, 1.0F);
        Fx.sound(level, player.position(), SoundEvents.GENERIC_SPLASH, 1.0F, 1.2F);

        Set<LivingEntity> hit = new HashSet<>();
        TaskScheduler.repeat(12, 1, i -> {
            if (!player.isAlive()) {
                return;
            }
            Vec3 pos = player.position().add(0.0, 0.9, 0.0);
            level.sendParticles(ParticleTypes.SPLASH, pos.x, pos.y, pos.z, 25, 0.5, 0.6, 0.5, 0.2);
            level.sendParticles(ParticleTypes.BUBBLE, pos.x, pos.y, pos.z, 10, 0.5, 0.6, 0.5, 0.1);
            level.sendParticles(ParticleTypes.BUBBLE_POP, pos.x, pos.y, pos.z, 6, 0.5, 0.6, 0.5, 0.05);
            player.fallDistance = 0.0F;

            for (LivingEntity e : Fx.enemiesAround(level, player, pos, 2.2)) {
                if (hit.add(e)) {
                    Fx.hit(player, e, 8.0F);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                    Fx.launch(e, player.getLookAngle().scale(0.9).add(0.0, 0.4, 0.0));
                    Vec3 c = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                    Fx.particles(level, ParticleTypes.SPLASH, c, 30, 0.4, 0.2);
                    Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 0.8F, 1.0F);
                }
            }
        });
        return true;
    }

    /** Целебный прилив: волна воды лечит игроков вокруг и замедляет врагов. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final double radius = 7.0;
        Vec3 c = player.position();

        Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 1.5F, 0.8F);
        Fx.sound(level, c, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.6F);

        // лечим себя и других игроков в радиусе
        AABB box = new AABB(c.x - radius, c.y - radius, c.z - radius, c.x + radius, c.y + radius, c.z + radius);
        List<Player> allies = level.getEntitiesOfClass(Player.class, box,
                p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(c) <= radius * radius);
        for (Player ally : allies) {
            ally.heal(6.0F);
            ally.clearFire();
            ally.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
            ally.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 400, 0));
            Fx.particles(level, ParticleTypes.HAPPY_VILLAGER, ally.position().add(0.0, 1.0, 0.0), 14, 0.4, 0.0);
        }

        // враги (не игроки) — урон и замедление
        for (LivingEntity e : Fx.enemiesAround(level, player, c, radius)) {
            if (e instanceof Player) {
                continue;
            }
            Fx.magic(player, e, 5.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
            Vec3 away = e.position().subtract(c);
            away = new Vec3(away.x, 0.0, away.z).normalize();
            Fx.launch(e, away.scale(0.6).add(0.0, 0.3, 0.0));
        }

        // анимация: расходящиеся волны и дождь над областью
        TaskScheduler.repeat(24, 1, i -> {
            if (i < 8) {
                Fx.ring(level, ParticleTypes.SPLASH, c.add(0.0, 0.2, 0.0), 1.0 + i * 0.85, 30 + i * 6, 0.0);
                Fx.ring(level, ParticleTypes.BUBBLE_POP, c.add(0.0, 0.5, 0.0), 1.0 + i * 0.85, 20 + i * 4, 0.0);
            }
            RandomSource random = level.random;
            for (int k = 0; k < 18; k++) {
                double a = random.nextDouble() * Math.PI * 2.0;
                double d = Math.sqrt(random.nextDouble()) * radius;
                level.sendParticles(ParticleTypes.RAIN,
                        c.x + Math.cos(a) * d, c.y + 3.0, c.z + Math.sin(a) * d,
                        1, 0.0, 0.2, 0.0, 0.0);
            }
            level.sendParticles(ParticleTypes.BUBBLE, c.x, c.y + 0.3, c.z, 6, 0.3, 0.8, 0.3, 0.05);
        });
        return true;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.SPLASH, c, 25, 0.4, 0.15);
        Fx.particles(level, ParticleTypes.BUBBLE_POP, c, 10, 0.4, 0.05);
        Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 0.6F, 1.4F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.DRIPPING_WATER, h.x, h.y, h.z, 1, 0.12, 0.1, 0.12, 0.0);
        level.sendParticles(ParticleTypes.BUBBLE_POP, h.x, h.y, h.z, 1, 0.15, 0.2, 0.15, 0.0);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.SPLASH, h.x, h.y, h.z, 2, 0.15, 0.1, 0.15, 0.0);
        }
    }
}
