package com.example.elementalblades.item;

import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Меч Тьмы: ПКМ — Теневой рывок, Shift+ПКМ — Бездна. */
public class DarkSwordItem extends ElementalSwordItem {
    public DarkSwordItem(Properties properties) {
        super(properties, 70, 280, ChatFormatting.DARK_PURPLE);
    }

    /** Теневой рывок: телепорт вперёд до 11 блоков, враги на пути получают урон и слепоту. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        Vec3 start = player.position();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        double maxDist = 11.0;
        Vec3 end = eye.add(look.scale(maxDist));

        BlockHitResult hit = level.clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double travel = hit.getType() == HitResult.Type.MISS
                ? maxDist
                : Math.max(0.0, eye.distanceTo(hit.getLocation()) - 0.7);

        // ищем свободное место для приземления, отступая назад по лучу
        Vec3 dest = null;
        for (double t = travel; t >= 1.5; t -= 0.5) {
            Vec3 candidate = eye.add(look.scale(t)).subtract(0.0, player.getEyeHeight(), 0.0);
            AABB moved = player.getBoundingBox().move(candidate.subtract(start));
            if (level.noCollision(player, moved)) {
                dest = candidate;
                break;
            }
        }
        if (dest == null) {
            return false;
        }

        Vec3 delta = dest.subtract(start);
        double length = delta.length();
        Vec3 dir = delta.scale(1.0 / length);

        // шлейф из теней вдоль пути
        for (double t = 0.0; t <= length; t += 0.35) {
            Vec3 p = start.add(dir.scale(t)).add(0.0, 0.9, 0.0);
            level.sendParticles(ParticleTypes.SQUID_INK, p.x, p.y, p.z, 2, 0.2, 0.4, 0.2, 0.02);
            level.sendParticles(ParticleTypes.PORTAL, p.x, p.y, p.z, 4, 0.3, 0.5, 0.3, 0.3);
            if (level.random.nextInt(4) == 0) {
                level.sendParticles(ParticleTypes.SCULK_SOUL, p.x, p.y, p.z, 1, 0.2, 0.3, 0.2, 0.01);
            }
        }
        Fx.particles(level, ParticleTypes.SMOKE, start.add(0.0, 1.0, 0.0), 30, 0.4, 0.05);

        // урон тем, кто стоял на пути
        AABB path = player.getBoundingBox().expandTowards(delta).inflate(1.3);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, t -> Fx.isValidTarget(player, t))) {
            Fx.hit(player, e, 8.0F);
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
            Fx.particles(level, ParticleTypes.SQUID_INK, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 20, 0.3, 0.1);
        }

        Fx.sound(level, start, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.6F);
        serverPlayer.connection.teleport(dest.x, dest.y, dest.z, player.getYRot(), player.getXRot());
        player.fallDistance = 0.0F;
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 1));
        Fx.sound(level, dest, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.8F);
        Fx.particles(level, ParticleTypes.REVERSE_PORTAL, dest.add(0.0, 1.0, 0.0), 40, 0.4, 0.15);
        return true;
    }

    /** Бездна: чёрная дыра в точке прицела 2.5 секунды затягивает врагов и схлопывается взрывом. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final Vec3 c = Fx.rayTarget(player, 18.0).add(0.0, 1.2, 0.0);
        final double radius = 8.0;
        final int duration = 50;

        Fx.sound(level, c, SoundEvents.ENDER_DRAGON_GROWL, 0.6F, 0.6F);

        TaskScheduler.repeat(duration, 1, i -> {
            // ядро
            level.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, 6, 0.25, 0.25, 0.25, 0.01);
            level.sendParticles(ParticleTypes.SMOKE, c.x, c.y, c.z, 5, 0.3, 0.3, 0.3, 0.02);

            // три закрученные спиральные руки
            for (int arm = 0; arm < 3; arm++) {
                for (int s = 0; s < 6; s++) {
                    double r = 0.8 + s * 1.0;
                    double angle = i * 0.35 - s * 0.5 + arm * (Math.PI * 2.0 / 3.0);
                    double x = c.x + Math.cos(angle) * r;
                    double z = c.z + Math.sin(angle) * r;
                    double y = c.y + Math.sin(angle * 2.0) * 0.3;
                    level.sendParticles(ParticleTypes.PORTAL, x, y, z, 2, 0.1, 0.1, 0.1, 0.1);
                    if (s % 2 == 0) {
                        level.sendParticles(ParticleTypes.REVERSE_PORTAL, x, y, z, 1, 0.1, 0.1, 0.1, 0.02);
                    }
                }
            }
            if (i % 12 == 0) {
                Fx.ring(level, ParticleTypes.SCULK_SOUL, c, radius * 0.8, 24, 0.0);
            }

            // притяжение и периодический урон
            for (LivingEntity e : Fx.enemiesAround(level, player, c, radius)) {
                Vec3 to = c.subtract(e.position().add(0.0, e.getBbHeight() * 0.5, 0.0));
                double dist = to.length();
                if (dist > 1.0) {
                    Vec3 pull = to.normalize().scale(Math.min(0.35, 0.12 + 0.6 / dist));
                    Fx.launch(e, e.getDeltaMovement().scale(0.5).add(pull));
                }
                if (i % 10 == 0) {
                    Fx.magic(player, e, 2.5F);
                    e.addEffect(new MobEffectInstance(MobEffects.WITHER, 40, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
                }
            }

            // финальное схлопывание
            if (i == duration - 1) {
                Fx.sound(level, c, SoundEvents.GENERIC_EXPLODE, 1.5F, 0.5F);
                level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 3, 0.5, 0.5, 0.5, 0.0);
                Fx.particles(level, ParticleTypes.REVERSE_PORTAL, c, 120, 0.5, 0.9);
                Fx.particles(level, ParticleTypes.SQUID_INK, c, 60, 0.4, 0.5);
                Fx.particles(level, ParticleTypes.SMOKE, c, 40, 0.6, 0.15);
                Fx.ring(level, ParticleTypes.SMOKE, c, 3.0, 36, 0.05);
                for (LivingEntity e : Fx.enemiesAround(level, player, c, radius)) {
                    Fx.magic(player, e, 12.0F);
                    Vec3 away = e.position().subtract(c);
                    away = new Vec3(away.x, 0.0, away.z).normalize();
                    Fx.launch(e, away.scale(1.3).add(0.0, 0.5, 0.0));
                }
            }
        });
        return true;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
        target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
        attacker.heal(1.0F);

        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.SMOKE, c, 12, 0.35, 0.05);
        Fx.particles(level, ParticleTypes.SCULK_SOUL, c, 3, 0.3, 0.02);
        Fx.particles(level, ParticleTypes.REVERSE_PORTAL, c, 10, 0.3, 0.2);
        Fx.sound(level, c, SoundEvents.SOUL_ESCAPE, 0.7F, 0.8F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.PORTAL, h.x, h.y, h.z, 3, 0.2, 0.3, 0.2, 0.3);
        level.sendParticles(ParticleTypes.SMOKE, h.x, h.y, h.z, 1, 0.15, 0.2, 0.15, 0.01);
        if (level.random.nextInt(4) == 0) {
            level.sendParticles(ParticleTypes.SCULK_SOUL, h.x, h.y, h.z, 1, 0.15, 0.2, 0.15, 0.01);
        }
    }
}
