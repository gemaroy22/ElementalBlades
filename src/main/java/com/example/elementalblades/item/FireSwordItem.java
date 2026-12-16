package com.example.elementalblades.item;

import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/** Меч Огня: ПКМ — Огненная волна, Shift+ПКМ — Метеор. */
public class FireSwordItem extends ElementalSwordItem {
    private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);

    public FireSwordItem(Properties properties) {
        super(properties, 0xFF8A1E, 80, 260, 200);
    }

    /** Огненная волна: веер настоящего пламени (display-блоки огня) расходится вперёд на ~10 блоков. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 look = player.getLookAngle();
        Vec3 flatRaw = new Vec3(look.x, 0.0, look.z).normalize();
        final Vec3 flat = flatRaw.lengthSqr() < 1.0E-4 ? new Vec3(0.0, 0.0, 1.0) : flatRaw;
        final Vec3 feet = player.position();
        final Vec3 origin = player.getEyePosition().subtract(0.0, 0.35, 0.0);
        final Set<LivingEntity> hit = new HashSet<>();

        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0));
        Fx.sound(level, feet, SoundEvents.BLAZE_SHOOT, 1.2F, 0.7F);
        Fx.sound(level, feet, SoundEvents.FIRECHARGE_USE, 1.0F, 0.8F);
        Fx.sound(level, feet, SoundEvents.FIRE_AMBIENT, 1.2F, 0.6F);
        Fx.screenFx(level, feet, 16.0, 0.9F, 8, Fx.argb(55, 255, 120, 20), 6);

        // 3D: семь языков пламени веером; растут и летят вперёд
        for (int k = -3; k <= 3; k++) {
            Vec3 dir = flat.yRot((float) (k * 0.22));
            Vec3 start = feet.add(dir.scale(1.6)).add(0.0, 0.7, 0.0);
            Vec3 end = feet.add(dir.scale(11.0)).add(0.0, 1.7, 0.0);
            Visual flame = Visual.block(level, Blocks.FIRE, start, new Vector3f(1.4F, 1.4F, 1.4F), new Quaternionf());
            flame.animateTo(end, new Vector3f(3.4F, 3.4F, 3.4F), new Quaternionf(), 9);
            flame.removeAfter(14);
        }
        // 3D: ударная волна по земле
        Visual.ringPulse(level, Blocks.ORANGE_STAINED_GLASS, feet.add(0.0, 0.15, 0.0), 2.0F, 20.0F, 8);

        TaskScheduler.repeat(9, 1, i -> {
            if (!player.isAlive()) {
                return;
            }
            double dist = 1.2 + i * 1.0;

            for (int k = -6; k <= 6; k++) {
                Vec3 dir = look.yRot((float) (k * 0.1));
                Vec3 p = origin.add(dir.scale(dist));
                level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, Fx.n(2), 0.08, 0.08, 0.08, 0.02);
                if (k % 2 == 0) {
                    level.sendParticles(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, Fx.n(1), 0.1, 0.1, 0.1, 0.01);
                }
                if ((k + i) % 4 == 0) {
                    level.sendParticles(ParticleTypes.LAVA, p.x, p.y, p.z, Fx.n(1), 0.1, 0.1, 0.1, 0.0);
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
                    Fx.sound(level, e.position(), SoundEvents.LAVA_POP, 0.8F, 1.0F);
                }
            }
        });
        return true;
    }

    /** Метеор: огненная глыба (магма + стекло + пламя) падает в точку прицела и взрывается. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final Vec3 target = Fx.rayTarget(player, 32.0);
        final double height = 22.0;
        final int steps = 14;
        final double radius = 5.0;

        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200, 0));
        Fx.sound(level, player.position(), SoundEvents.GHAST_SHOOT, 1.0F, 0.6F);
        Fx.sound(level, target, SoundEvents.BLAZE_SHOOT, 1.2F, 0.5F);
        Fx.sound(level, target, SoundEvents.FIRE_AMBIENT, 1.5F, 0.5F);
        Fx.shake(level, target, 40.0, 0.5F, 14);

        // 3D: предупреждающая метка на земле, сжимается к моменту удара
        final Visual warnA = Visual.disc(level, Blocks.MAGMA_BLOCK, target.add(0.0, 0.07, 0.0), 11.0F, 0.05F, UP, 0.0F);
        final Visual warnB = Visual.disc(level, Blocks.RED_STAINED_GLASS, target.add(0.0, 0.12, 0.0), 11.0F, 0.05F, UP,
                (float) (Math.PI / 4.0));
        warnA.resize(5.5F, 0.05F, 5.5F, steps - 3);
        warnB.resize(5.5F, 0.05F, 5.5F, steps - 3);

        // 3D: сам метеор — раскалённое ядро, стеклянная оболочка и хвост из огня
        Vec3 from = target.add(7.0, height, 4.0);
        Vec3 land = target.add(0.0, 1.6, 0.0);
        final Visual rock = Visual.cube(level, Blocks.MAGMA_BLOCK, from, 3.0F);
        final Visual shell = Visual.cube(level, Blocks.ORANGE_STAINED_GLASS, from, 4.2F);
        final Visual tail = Visual.block(level, Blocks.FIRE, from.add(0.0, 3.0, 0.0),
                new Vector3f(3.6F, 5.0F, 3.6F), new Quaternionf());
        rock.animateTo(land, new Vector3f(3.0F, 3.0F, 3.0F), Visual.spin(170.0F, 0.6F, 0.7F, 0.3F), steps - 3);
        shell.animateTo(land, new Vector3f(4.2F, 4.2F, 4.2F), Visual.spin(-170.0F, 0.3F, 0.7F, 0.6F), steps - 3);
        tail.animateTo(land.add(0.0, 3.0, 0.0), new Vector3f(3.6F, 5.0F, 3.6F), new Quaternionf(), steps - 3);

        TaskScheduler.repeat(steps, 1, i -> {
            // предупреждающее кольцо на земле
            Fx.ring(level, ParticleTypes.FLAME, target.add(0.0, 0.2, 0.0), radius, 30, 0.0);
            Fx.ring(level, ParticleTypes.SMALL_FLAME, target.add(0.0, 0.2, 0.0), radius * 0.55, 16, 0.0);

            // дымный след
            double y = height - i * (height / (steps - 1));
            Vec3 m = target.add(0.0, y, 0.0);
            level.sendParticles(ParticleTypes.LAVA, m.x, m.y, m.z, Fx.n(6), 0.5, 0.5, 0.5, 0.0);
            level.sendParticles(ParticleTypes.FLAME, m.x, m.y, m.z, Fx.n(25), 0.6, 0.6, 0.6, 0.05);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, m.x, m.y + 1.0, m.z, Fx.n(8), 0.4, 0.8, 0.4, 0.02);

            if (i == steps - 1) {
                rock.remove();
                shell.remove();
                tail.remove();
                warnA.remove();
                warnB.remove();
                meteorImpact(level, player, target, radius);
            }
        });
        return true;
    }

    private static void meteorImpact(ServerLevel level, Player player, Vec3 center, double radius) {
        Fx.sound(level, center, SoundEvents.GENERIC_EXPLODE, 2.0F, 0.7F);
        Fx.sound(level, center, SoundEvents.DRAGON_FIREBALL_EXPLODE, 1.5F, 0.8F);
        Fx.sound(level, center, SoundEvents.LAVA_EXTINGUISH, 1.5F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y + 0.5, center.z, Fx.n(1), 0.0, 0.0, 0.0, 0.0);
        Fx.particles(level, ParticleTypes.LAVA, center.add(0.0, 0.5, 0.0), 40, 1.5, 0.0);
        Fx.screenFx(level, center, 48.0, 3.0F, 20, Fx.argb(150, 255, 170, 60), 10);

        // 3D: огненный шар (два вложенных стеклянных куба) раздувается и гаснет
        final Visual ballA = Visual.cube(level, Blocks.ORANGE_STAINED_GLASS, center.add(0.0, 1.5, 0.0), 3.0F);
        final Visual ballB = Visual.block(level, Blocks.YELLOW_STAINED_GLASS, center.add(0.0, 1.5, 0.0),
                new Vector3f(2.0F, 2.0F, 2.0F), Visual.spin(45.0F, 0.0F, 1.0F, 1.0F));
        ballA.resize(10.0F, 10.0F, 10.0F, 5);
        ballB.resize(7.0F, 7.0F, 7.0F, 5);
        TaskScheduler.schedule(7, () -> {
            ballA.shrinkAndRemove(4);
            ballB.shrinkAndRemove(4);
        });
        // 3D: столб пламени и волны по земле
        Visual.block(level, Blocks.ORANGE_STAINED_GLASS, center.add(0.0, 6.0, 0.0),
                new Vector3f(2.6F, 12.0F, 2.6F), new Quaternionf()).shrinkAndRemove(8);
        Visual.ringPulse(level, Blocks.ORANGE_STAINED_GLASS, center.add(0.0, 0.2, 0.0), 2.0F, (float) (radius * 2.0 + 4.0), 7);
        TaskScheduler.schedule(3, () ->
                Visual.ringPulse(level, Blocks.MAGMA_BLOCK, center.add(0.0, 0.15, 0.0), 1.5F, (float) (radius * 2.0 + 8.0), 8));

        TaskScheduler.repeat(6, 1, i ->
                Fx.ring(level, ParticleTypes.FLAME, center.add(0.0, 0.3, 0.0), 1.0 + i * 0.9, 24 + i * 6, 0.03));

        for (LivingEntity e : Fx.enemiesAround(level, player, center, radius + 0.5)) {
            Fx.hit(player, e, 14.0F);
            e.setSecondsOnFire(8);
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0)); // подсветка целей
            Vec3 away = e.position().subtract(center);
            away = new Vec3(away.x, 0.0, away.z).normalize();
            Fx.launch(e, away.scale(1.0).add(0.0, 0.6, 0.0));
        }
    }

    /** Пылающий круг: шесть языков пламени кружат вокруг тебя 4 секунды и жгут врагов рядом. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final int duration = 80;
        final int count = 6;
        Vec3 start = player.position();

        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 120, 0));
        Fx.sound(level, start, SoundEvents.BLAZE_SHOOT, 1.0F, 0.5F);
        Fx.sound(level, start, SoundEvents.FIRE_AMBIENT, 1.5F, 0.7F);
        Fx.screenFx(level, start, 16.0, 0.7F, 8, Fx.argb(50, 255, 120, 20), 6);

        // 3D: раскалённая площадка под ногами и шесть языков пламени
        final Visual padA = Visual.disc(level, Blocks.MAGMA_BLOCK, start.add(0.0, 0.07, 0.0), 1.0F, 0.05F, UP, 0.0F);
        final Visual padB = Visual.disc(level, Blocks.ORANGE_STAINED_GLASS, start.add(0.0, 0.12, 0.0), 1.0F, 0.05F, UP,
                (float) (Math.PI / 4.0));
        padA.resize(8.0F, 0.05F, 8.0F, 6);
        padB.resize(8.0F, 0.05F, 8.0F, 6);
        final Visual[] flames = new Visual[count];
        for (int k = 0; k < count; k++) {
            flames[k] = Visual.block(level, Blocks.FIRE, start.add(0.0, 0.9, 0.0),
                    new Vector3f(1.8F, 1.8F, 1.8F), new Quaternionf());
        }

        TaskScheduler.repeat(duration, 1, i -> {
            if (i == duration - 1) {
                padA.shrinkAndRemove(4);
                padB.shrinkAndRemove(4);
                for (Visual v : flames) {
                    v.shrinkAndRemove(4);
                }
            }
            if (!player.isAlive() || player.level() != level) {
                return;
            }
            Vec3 c = player.position();
            padA.setAnchor(c.add(0.0, 0.07, 0.0));
            padB.setAnchor(c.add(0.0, 0.12, 0.0));
            for (Visual v : flames) {
                v.setAnchor(c);
            }
            if (i % 3 == 0 && i < duration - 4) {
                for (int k = 0; k < count; k++) {
                    double theta = i * 0.3 + k * (Math.PI * 2.0 / count);
                    Vec3 offset = new Vec3(Math.cos(theta) * 3.0, 0.9, Math.sin(theta) * 3.0);
                    flames[k].animate(offset, new Vector3f(1.8F, 1.8F, 1.8F), new Quaternionf(), 3);
                }
                padB.spinTo(Visual.spin(i * 6.0F, 0.0F, 1.0F, 0.0F), 3);
            }

            Fx.ring(level, ParticleTypes.FLAME, c.add(0.0, 0.2, 0.0), 3.0, 18, 0.0);
            if (i % 20 == 0) {
                Fx.sound(level, c, SoundEvents.FIRE_AMBIENT, 1.2F, 0.8F);
                Fx.shake(level, c, 12.0, 0.4F, 6);
            }
            if (i % 10 == 5) {
                for (LivingEntity e : Fx.enemiesAround(level, player, c.add(0.0, 1.0, 0.0), 4.2)) {
                    Fx.magic(player, e, 4.0F);
                    e.setSecondsOnFire(4);
                    Vec3 away = e.position().subtract(c);
                    away = new Vec3(away.x, 0.0, away.z).normalize();
                    Fx.launch(e, away.scale(0.5).add(0.0, 0.25, 0.0));
                    Fx.sound(level, e.position(), SoundEvents.LAVA_POP, 0.8F, 1.0F);
                }
            }
        });
        return true;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return ParticleTypes.FLAME;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.LAVA;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.setSecondsOnFire(5);
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.FLAME, c, 18, 0.35, 0.06);
        Fx.particles(level, ParticleTypes.SMALL_FLAME, c, 10, 0.4, 0.04);
        Fx.particles(level, ParticleTypes.LAVA, c, 4, 0.3, 0.0);
        Fx.sound(level, c, SoundEvents.FIRECHARGE_USE, 0.6F, 1.3F);
        Fx.sound(level, c, SoundEvents.LAVA_POP, 0.7F, 1.2F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.FLAME, h.x, h.y, h.z, Fx.n(2), 0.12, 0.2, 0.12, 0.01);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.LAVA, h.x, h.y, h.z, Fx.n(1), 0.1, 0.1, 0.1, 0.0);
        }
    }

    /** В руке: огнестойкость. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, true));
    }
}
