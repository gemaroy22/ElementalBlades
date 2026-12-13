package com.example.elementalblades.item;

import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Меч Шторма: ПКМ — Удар молнии (с цепной дугой), Shift+ПКМ — Грозовой вихрь. */
public class StormSwordItem extends ElementalSwordItem {
    public StormSwordItem(Properties properties) {
        super(properties, 80, 300, ChatFormatting.YELLOW);
    }

    /** Молния в точку прицела + цепная дуга на ближайших врагов. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        Vec3 target = Fx.rayTarget(player, 32.0);

        spawnBolt(level, target);
        Fx.ring(level, ParticleTypes.ELECTRIC_SPARK, target.add(0.0, 0.2, 0.0), 2.5, 24, 0.1);
        Fx.particles(level, ParticleTypes.CLOUD, target.add(0.0, 0.5, 0.0), 12, 0.5, 0.05);
        Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, target.add(0.0, 1.0, 0.0), 40, 0.6, 0.4);

        Set<LivingEntity> struck = new HashSet<>(Fx.enemiesAround(level, player, target, 3.5));
        for (LivingEntity e : struck) {
            Fx.magic(player, e, 11.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
            Fx.launch(e, new Vec3(0.0, 0.55, 0.0));
        }

        List<LivingEntity> chain = new ArrayList<>(Fx.enemiesAround(level, player, target, 9.0));
        chain.removeAll(struck);
        chain.sort(Comparator.comparingDouble(e -> e.distanceToSqr(target)));

        Vec3 previous = target.add(0.0, 1.0, 0.0);
        int links = Math.min(3, chain.size());
        for (int i = 0; i < links; i++) {
            LivingEntity e = chain.get(i);
            final Vec3 from = previous;
            previous = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
            TaskScheduler.schedule(4 + i * 3, () -> {
                if (!e.isAlive()) {
                    return;
                }
                Vec3 to = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
                Fx.line(level, ParticleTypes.ELECTRIC_SPARK, from, to, 0.25);
                Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, to, 25, 0.4, 0.3);
                Fx.sound(level, to, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8F, 1.6F);
                Fx.magic(player, e, 6.0F);
            });
        }
        return true;
    }

    /** Грозовой вихрь: смерч вокруг игрока подбрасывает и бьёт врагов, иногда разит молниями. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final int duration = 60;

        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 1));
        Fx.sound(level, player.position(), SoundEvents.TRIDENT_THUNDER, 1.0F, 1.2F);

        TaskScheduler.repeat(duration, 1, i -> {
            if (!player.isAlive() || player.level() != level) {
                return;
            }
            Vec3 c = player.position();
            player.fallDistance = 0.0F;

            // воронка: две спиральные руки, расширяющиеся вверх
            for (int h = 0; h < 10; h++) {
                double radius = 0.5 + h * 0.4;
                double angle = i * 0.55 + h * 0.8;
                double y = c.y + 0.1 + h * 0.45;
                for (int arm = 0; arm < 2; arm++) {
                    double a = angle + arm * Math.PI;
                    double x = c.x + Math.cos(a) * radius;
                    double z = c.z + Math.sin(a) * radius;
                    level.sendParticles(ParticleTypes.CLOUD, x, y, z, 1, 0.05, 0.05, 0.05, 0.0);
                    if ((h + i) % 4 == 0) {
                        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 1, 0.1, 0.1, 0.1, 0.0);
                    }
                }
            }

            if (i % 15 == 0) {
                Fx.sound(level, c, SoundEvents.ENDER_DRAGON_FLAP, 0.8F, 1.6F);
            }

            // подброс и урон
            if (i % 8 == 2) {
                for (LivingEntity e : Fx.enemiesAround(level, player, c.add(0.0, 2.0, 0.0), 6.5)) {
                    Fx.magic(player, e, 4.0F);
                    Vec3 toward = c.subtract(e.position());
                    toward = new Vec3(toward.x, 0.0, toward.z).normalize().scale(0.25);
                    Fx.launch(e, new Vec3(toward.x, 0.7, toward.z));
                }
            }

            // случайные молнии
            if (i % 20 == 19) {
                List<LivingEntity> enemies = Fx.enemiesAround(level, player, c, 8.0);
                if (!enemies.isEmpty()) {
                    LivingEntity e = enemies.get(level.random.nextInt(enemies.size()));
                    spawnBolt(level, e.position());
                    Fx.magic(player, e, 9.0F);
                }
            }
        });
        return true;
    }

    private static void spawnBolt(ServerLevel level, Vec3 pos) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt == null) {
            return;
        }
        bolt.moveTo(pos.x, pos.y, pos.z);
        bolt.setVisualOnly(true); // без поджогов и урона по миру — урон наносим сами
        level.addFreshEntity(bolt);
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, c, 25, 0.4, 0.4);
        Fx.particles(level, ParticleTypes.CLOUD, c, 6, 0.3, 0.05);
        Fx.sound(level, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4F, 1.8F);

        if (attacker instanceof Player player && level.random.nextFloat() < 0.2F) {
            spawnBolt(level, target.position());
            Fx.magic(player, target, 5.0F);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
        }
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, h.x, h.y, h.z, 2, 0.2, 0.3, 0.2, 0.2);
        if (level.random.nextInt(4) == 0) {
            level.sendParticles(ParticleTypes.CLOUD, h.x, h.y, h.z, 1, 0.1, 0.1, 0.1, 0.01);
        }
    }
}
