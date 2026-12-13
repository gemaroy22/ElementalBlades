package com.example.elementalblades.item;

import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Меч Огня: ПКМ — Огненная волна, Shift+ПКМ — Метеор. */
public class FireSwordItem extends ElementalSwordItem {
    public FireSwordItem(Properties properties) {
        super(properties, 80, 260, ChatFormatting.GOLD);
    }

    /** Огненная волна: веер пламени расходится вперёд на ~10 блоков. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        Vec3 origin = player.getEyePosition().subtract(0.0, 0.35, 0.0);
        Vec3 look = player.getLookAngle();
        Set<LivingEntity> hit = new HashSet<>();

        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0));
        Fx.sound(level, player.position(), SoundEvents.BLAZE_SHOOT, 1.2F, 0.7F);
        Fx.sound(level, player.position(), SoundEvents.FIRECHARGE_USE, 1.0F, 0.8F);

        TaskScheduler.repeat(9, 1, i -> {
            if (!player.isAlive()) {
                return;
            }
            double dist = 1.2 + i * 1.0;

            for (int k = -6; k <= 6; k++) {
                Vec3 dir = look.yRot((float) (k * 0.1));
                Vec3 p = origin.add(dir.scale(dist));
                level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 2, 0.08, 0.08, 0.08, 0.02);
                if (k % 2 == 0) {
                    level.sendParticles(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.01);
                }
                if ((k + i) % 4 == 0) {
                    level.sendParticles(ParticleTypes.LAVA, p.x, p.y, p.z, 1, 0.1, 0.1, 0.1, 0.0);
                }
            }

            Vec3 center = origin.add(look.scale(dist));
            double radius = 1.3 + dist * 0.3;
            for (LivingEntity e : Fx.enemiesAround(level, player, center, radius)) {
                if (hit.add(e)) {
                    Fx.hit(player, e, 9.0F);
                    e.setSecondsOnFire(6);
                    Fx.launch(e, look.scale(0.9).add(0.0, 0.35, 0.0));
                    Fx.particles(level, ParticleTypes.FLAME, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 25, 0.4, 0.08);
                    Fx.sound(level, e.position(), SoundEvents.FIRECHARGE_USE, 0.7F, 1.1F);
                }
            }
        });
        return true;
    }

    /** Метеор: через ~0.7 с в точку прицела падает огненная глыба и взрывается. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        Vec3 target = Fx.rayTarget(player, 32.0);
        final double height = 20.0;
        final int steps = 14;
        final double radius = 5.0;

        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0));
        Fx.sound(level, player.position(), SoundEvents.GHAST_SHOOT, 1.0F, 0.6F);
        Fx.sound(level, target, SoundEvents.BLAZE_SHOOT, 1.2F, 0.5F);

        TaskScheduler.repeat(steps, 1, i -> {
            // предупреждающее кольцо на земле
            Fx.ring(level, ParticleTypes.FLAME, target.add(0.0, 0.2, 0.0), radius, 30, 0.0);
            Fx.ring(level, ParticleTypes.SMALL_FLAME, target.add(0.0, 0.2, 0.0), radius * 0.55, 16, 0.0);

            // сама глыба
            double y = height - i * (height / (steps - 1));
            Vec3 m = target.add(0.0, y, 0.0);
            level.sendParticles(ParticleTypes.LAVA, m.x, m.y, m.z, 6, 0.5, 0.5, 0.5, 0.0);
            level.sendParticles(ParticleTypes.FLAME, m.x, m.y, m.z, 25, 0.6, 0.6, 0.6, 0.05);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, m.x, m.y + 1.0, m.z, 8, 0.4, 0.8, 0.4, 0.02);

            if (i == steps - 1) {
                meteorImpact(level, player, target, radius);
            }
        });
        return true;
    }

    private static void meteorImpact(ServerLevel level, Player player, Vec3 center, double radius) {
        Fx.sound(level, center, SoundEvents.GENERIC_EXPLODE, 2.0F, 0.7F);
        Fx.sound(level, center, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.5F, 0.8F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.5, center.z, 1, 0.0, 0.0, 0.0, 0.0);
        Fx.particles(level, ParticleTypes.LAVA, center.add(0.0, 0.5, 0.0), 40, 1.5, 0.0);

        TaskScheduler.repeat(6, 1, i ->
                Fx.ring(level, ParticleTypes.FLAME, center.add(0.0, 0.3, 0.0), 1.0 + i * 0.9, 24 + i * 6, 0.03));

        for (LivingEntity e : Fx.enemiesAround(level, player, center, radius + 0.5)) {
            Fx.hit(player, e, 14.0F);
            e.setSecondsOnFire(8);
            Vec3 away = e.position().subtract(center);
            away = new Vec3(away.x, 0.0, away.z).normalize();
            Fx.launch(e, away.scale(1.0).add(0.0, 0.6, 0.0));
        }
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.setSecondsOnFire(5);
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.FLAME, c, 18, 0.35, 0.06);
        Fx.particles(level, ParticleTypes.SMALL_FLAME, c, 10, 0.4, 0.04);
        Fx.particles(level, ParticleTypes.LAVA, c, 4, 0.3, 0.0);
        Fx.sound(level, c, SoundEvents.FIRECHARGE_USE, 0.6F, 1.3F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, 2, 0.12, 0.2, 0.12, 0.01);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.LAVA, h.x, h.y, h.z, 1, 0.1, 0.1, 0.1, 0.0);
        }
    }
}
