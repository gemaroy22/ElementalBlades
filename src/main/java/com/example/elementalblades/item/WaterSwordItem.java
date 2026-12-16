package com.example.elementalblades.item;

import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Меч Воды: ПКМ — Приливный рывок, Shift+ПКМ — Целебный прилив. */
public class WaterSwordItem extends ElementalSwordItem {
    public WaterSwordItem(Properties properties) {
        super(properties, 0x3FC8F0, 60, 260, 220);
    }

    /** Приливный рывок: бросок вперёд в водяном пузыре, за тобой остаются волновые кольца. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        Vec3 look = player.getLookAngle();
        Fx.launch(player, new Vec3(look.x * 1.7, look.y * 0.8 + 0.15, look.z * 1.7));
        player.fallDistance = 0.0F;
        player.clearFire();
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20, 1));

        Vec3 start = player.position();
        Fx.sound(level, start, SoundEvents.TRIDENT_RIPTIDE_1, 1.0F, 1.0F);
        Fx.sound(level, start, SoundEvents.GENERIC_SPLASH, 1.0F, 1.2F);
        Fx.sound(level, start, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.0F, 1.0F);
        Fx.screenFx(level, start, 14.0, 0.8F, 8, Fx.argb(50, 70, 170, 255), 8);

        // 3D: водяной пузырь вокруг игрока на время рывка
        final Visual bubbleOuter = Visual.block(level, Blocks.LIGHT_BLUE_STAINED_GLASS, start.add(0.0, 1.0, 0.0),
                new Vector3f(1.5F, 2.2F, 1.5F), new Quaternionf());
        final Visual bubbleInner = Visual.block(level, Blocks.CYAN_STAINED_GLASS, start.add(0.0, 1.0, 0.0),
                new Vector3f(1.1F, 1.8F, 1.1F), Visual.spin(45.0F, 0.0F, 1.0F, 0.0F));

        final Set<LivingEntity> hit = new HashSet<>();
        TaskScheduler.repeat(12, 1, i -> {
            if (i == 11) {
                bubbleOuter.shrinkAndRemove(4);
                bubbleInner.shrinkAndRemove(4);
            }
            if (!player.isAlive()) {
                return;
            }
            Vec3 pos = player.position().add(0.0, 0.9, 0.0);
            bubbleOuter.setAnchor(player.position().add(0.0, 1.0, 0.0));
            bubbleInner.setAnchor(player.position().add(0.0, 1.0, 0.0));

            // 3D: кольцо-волна перпендикулярно направлению рывка, расширяется и пропадает
            if (i < 10) {
                Visual ring = Visual.disc(level, Blocks.LIGHT_BLUE_STAINED_GLASS, pos, 1.4F, 0.06F,
                        player.getLookAngle(), 0.0F);
                ring.resize(4.8F, 0.06F, 4.8F, 5);
                ring.removeAfter(9);
            }

            level.sendParticles(ParticleTypes.SPLASH, pos.x, pos.y, pos.z, Fx.n(25), 0.5, 0.6, 0.5, 0.2);
            level.sendParticles(ParticleTypes.BUBBLE, pos.x, pos.y, pos.z, Fx.n(10), 0.5, 0.6, 0.5, 0.1);
            level.sendParticles(ParticleTypes.BUBBLE_POP, pos.x, pos.y, pos.z, Fx.n(6), 0.5, 0.6, 0.5, 0.05);
            player.fallDistance = 0.0F;

            for (LivingEntity e : Fx.enemiesAround(level, player, pos, 2.2)) {
                if (hit.add(e)) {
                    Fx.hit(player, e, 8.0F);
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
                    Fx.launch(e, player.getLookAngle().scale(0.9).add(0.0, 0.4, 0.0));
                    Vec3 c = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                    Fx.particles(level, ParticleTypes.SPLASH, c, 30, 0.4, 0.2);
                    Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 0.8F, 1.0F);
                    Fx.sound(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 0.8F, 1.1F);
                }
            }
        });
        return true;
    }

    /** Целебный прилив: над головой собирается водяная сфера, затем она лопается волнами и дождём. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final double radius = 7.0;
        Vec3 start = player.position();

        Fx.sound(level, start, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.6F);
        Fx.sound(level, start, SoundEvents.AMBIENT_UNDERWATER_ENTER, 1.0F, 1.0F);
        Fx.sound(level, start, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 1.5F, 1.0F);

        // 3D: сфера из двух вращающихся стеклянных кубов
        final Visual orbOuter = Visual.cube(level, Blocks.LIGHT_BLUE_STAINED_GLASS, start.add(0.0, 3.0, 0.0), 0.3F);
        final Visual orbInner = Visual.cube(level, Blocks.CYAN_STAINED_GLASS, start.add(0.0, 3.0, 0.0), 0.2F);
        orbOuter.resize(1.9F, 1.9F, 1.9F, 8);
        orbInner.resize(1.3F, 1.3F, 1.3F, 8);

        TaskScheduler.repeat(10, 1, i -> {
            if (!player.isAlive()) {
                return;
            }
            Vec3 pos = player.position().add(0.0, 3.0, 0.0);
            orbOuter.setAnchor(pos);
            orbInner.setAnchor(pos);
            if (i % 2 == 1) {
                float deg = i * 26.0F;
                orbOuter.spinTo(Visual.spin(deg, 0.3F, 1.0F, 0.2F), 2);
                orbInner.spinTo(Visual.spin(-deg * 1.3F, 1.0F, 0.3F, 0.0F), 2);
            }
            Fx.particles(level, ParticleTypes.BUBBLE_POP, pos, 3, 0.8, 0.02);
        });

        // через 10 тиков сфера лопается
        TaskScheduler.schedule(10, () -> {
            orbOuter.shrinkAndRemove(4);
            orbInner.shrinkAndRemove(4);
            if (!player.isAlive()) {
                return;
            }
            Vec3 c = player.position();
            heal(level, player, c, radius);
            burstEffects(level, c, radius);
        });
        return true;
    }

    private void heal(ServerLevel level, Player player, Vec3 c, double radius) {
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
    }

    private void burstEffects(ServerLevel level, Vec3 c, double radius) {
        Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 1.5F, 0.8F);
        Fx.sound(level, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2F, 0.7F);
        Fx.sound(level, c, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.2F);
        Fx.screenFx(level, c, 20.0, 1.0F, 10, Fx.argb(70, 90, 190, 255), 12);

        // 3D: три волны, расходящиеся по земле
        for (int w = 0; w < 3; w++) {
            final int delay = w * 3;
            TaskScheduler.schedule(delay, () ->
                    Visual.ringPulse(level, Blocks.LIGHT_BLUE_STAINED_GLASS, c.add(0.0, 0.15, 0.0),
                            1.5F, (float) (radius * 2.0), 8));
        }

        // 3D: стеклянные "капли" падают сверху
        RandomSource random = level.random;
        for (int k = 0; k < 12; k++) {
            double a = random.nextDouble() * Math.PI * 2.0;
            double d = Math.sqrt(random.nextDouble()) * radius;
            Vec3 top = c.add(Math.cos(a) * d, 7.0, Math.sin(a) * d);
            Vec3 bottom = c.add(Math.cos(a) * d, 0.8, Math.sin(a) * d);
            Visual drop = Visual.block(level, Blocks.LIGHT_BLUE_STAINED_GLASS, top,
                    new Vector3f(0.08F, 1.6F, 0.08F), new Quaternionf());
            drop.animateTo(bottom, new Vector3f(0.08F, 1.6F, 0.08F), new Quaternionf(), 6);
            drop.removeAfter(11);
        }

        TaskScheduler.repeat(24, 1, i -> {
            if (i < 8) {
                Fx.ring(level, ParticleTypes.SPLASH, c.add(0.0, 0.2, 0.0), 1.0 + i * 0.85, 30 + i * 6, 0.0);
                Fx.ring(level, ParticleTypes.BUBBLE_POP, c.add(0.0, 0.5, 0.0), 1.0 + i * 0.85, 20 + i * 4, 0.0);
            }
            RandomSource rnd = level.random;
            for (int k = 0; k < 18; k++) {
                double a = rnd.nextDouble() * Math.PI * 2.0;
                double d = Math.sqrt(rnd.nextDouble()) * radius;
                level.sendParticles(ParticleTypes.RAIN,
                        c.x + Math.cos(a) * d, c.y + 3.0, c.z + Math.sin(a) * d, Fx.n(1), 0.0, 0.2, 0.0, 0.0);
            }
            level.sendParticles(ParticleTypes.BUBBLE, c.x, c.y + 0.3, c.z, Fx.n(6), 0.3, 0.8, 0.3, 0.05);
        });
    }

    /** Ледяная клетка: в точке прицела растут ледяные шипы, враги вмерзают в лёд, через 3 секунды лёд раскалывается. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        final Vec3 target = Fx.rayTarget(player, 20.0);
        final double radius = 4.5;

        Fx.sound(level, target, SoundEvents.GLASS_BREAK, 1.2F, 0.6F);
        Fx.sound(level, target, SoundEvents.POWDER_SNOW_PLACE, 1.5F, 0.7F);
        Fx.sound(level, target, SoundEvents.PLAYER_HURT_FREEZE, 1.2F, 0.8F);
        Fx.screenFx(level, target, 30.0, 1.2F, 8, Fx.argb(60, 170, 230, 255), 8);
        Visual.ringPulse(level, Blocks.LIGHT_BLUE_STAINED_GLASS, target.add(0.0, 0.15, 0.0), 2.0F,
                (float) (radius * 2.2), 6);

        final List<Visual> ice = new ArrayList<>();

        // 3D: кольцо ледяных шипов вырастает из земли
        for (int k = 0; k < 8; k++) {
            double a = k * (Math.PI * 2.0 / 8.0);
            Vec3 base = target.add(Math.cos(a) * 3.2, 0.1, Math.sin(a) * 3.2);
            Quaternionf lean = Visual.spin(16.0F, (float) -Math.sin(a), 0.0F, (float) Math.cos(a));
            Visual spike = Visual.block(level, Blocks.BLUE_ICE, base, new Vector3f(0.5F, 0.2F, 0.5F), lean);
            spike.animateTo(base.add(0.0, 1.4, 0.0), new Vector3f(0.5F, 2.8F, 0.5F), lean, 4);
            ice.add(spike);
        }

        // 3D: каждый враг запечатан в ледяной блок
        for (LivingEntity e : Fx.enemiesAround(level, player, target, radius)) {
            Fx.magic(player, e, 6.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 70, 6));
            e.setTicksFrozen(160);
            float w = e.getBbWidth() + 0.7F;
            float h = e.getBbHeight() + 0.5F;
            ice.add(Visual.block(level, Blocks.ICE, e.position().add(0.0, h / 2.0 - 0.1, 0.0),
                    new Vector3f(w, h, w), new Quaternionf()));
            Fx.sound(level, e.position(), SoundEvents.GLASS_PLACE, 1.0F, 0.8F);
        }

        // через 3 секунды лёд раскалывается
        TaskScheduler.schedule(60, () -> {
            Fx.sound(level, target, SoundEvents.GLASS_BREAK, 1.5F, 0.9F);
            Fx.shake(level, target, 20.0, 1.0F, 6);
            for (Visual v : ice) {
                v.shrinkAndRemove(4);
            }
            for (LivingEntity e : Fx.enemiesAround(level, player, target, radius)) {
                Fx.magic(player, e, 4.0F);
            }
        });
        return true;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return ParticleTypes.SPLASH;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.BUBBLE_POP;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.SPLASH, c, 25, 0.4, 0.15);
        Fx.particles(level, ParticleTypes.BUBBLE_POP, c, 10, 0.4, 0.05);
        Fx.sound(level, c, SoundEvents.GENERIC_SPLASH, 0.6F, 1.4F);
        Fx.sound(level, c, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.8F, 1.3F);
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.DRIPPING_WATER, h.x, h.y, h.z, Fx.n(1), 0.12, 0.1, 0.12, 0.0);
        level.sendParticles(ParticleTypes.BUBBLE_POP, h.x, h.y, h.z, Fx.n(1), 0.15, 0.2, 0.15, 0.0);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.SPLASH, h.x, h.y, h.z, Fx.n(2), 0.15, 0.1, 0.15, 0.0);
        }
    }

    /** В руке: подводное дыхание, а в воде ещё и грация дельфина. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, true));
        if (player.isInWaterOrBubble()) {
            player.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, true));
        }
    }
}
