package com.example.elementalblades.item;

import com.example.elementalblades.util.Fx;
import com.example.elementalblades.util.TaskScheduler;
import com.example.elementalblades.util.Visual;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Меч Шторма: ПКМ — Удар молнии (с цепной дугой), Shift+ПКМ — Грозовой вихрь. */
public class StormSwordItem extends ElementalSwordItem {
    public StormSwordItem(Properties properties) {
        super(properties, 0xFFE53A, 80, 300, 120);
    }

    /** Молния в точку прицела, дуга от меча и цепная дуга на ближайших врагов. */
    @Override
    protected boolean primary(ServerLevel level, Player player) {
        final Vec3 target = Fx.rayTarget(player, 32.0);

        spawnBolt(level, target);
        Fx.sound(level, target, SoundEvents.LIGHTNING_BOLT_THUNDER, 2.0F, 1.0F);
        Fx.sound(level, player.position(), SoundEvents.TRIDENT_THUNDER, 1.0F, 1.4F);
        Fx.screenFx(level, target, 28.0, 1.8F, 8, Fx.argb(110, 255, 255, 235), 5);

        // 3D: светящаяся дуга от меча к точке удара и ударная волна по земле
        Visual.lightning(level, Fx.handPos(player), target.add(0.0, 1.0, 0.0));
        Visual.ringPulse(level, Blocks.YELLOW_STAINED_GLASS, target.add(0.0, 0.15, 0.0), 1.5F, 8.0F, 5);

        Fx.ring(level, ParticleTypes.ELECTRIC_SPARK, target.add(0.0, 0.2, 0.0), 2.5, 24, 0.1);
        Fx.particles(level, ParticleTypes.CLOUD, target.add(0.0, 0.5, 0.0), 12, 0.5, 0.05);
        Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, target.add(0.0, 1.0, 0.0), 40, 0.6, 0.4);

        Set<LivingEntity> struck = new HashSet<>(Fx.enemiesAround(level, player, target, 3.5));
        for (LivingEntity e : struck) {
            Fx.magic(player, e, 11.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 3));
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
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
                Visual.lightning(level, from, to);
                Fx.line(level, ParticleTypes.ELECTRIC_SPARK, from, to, 0.25);
                Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, to, 25, 0.4, 0.3);
                Fx.sound(level, to, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8F, 1.6F);
                Fx.shake(level, to, 12.0, 0.8F, 4);
                Fx.magic(player, e, 6.0F);
            });
        }
        return true;
    }

    /** Грозовой вихрь: смерч из плит и четыре меча-спутника вращаются вокруг тебя, подбрасывая врагов. */
    @Override
    protected boolean secondary(ServerLevel level, Player player) {
        final int duration = 60;
        final int layerCount = 7;
        final int swordCount = 4;

        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 1));
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 120, 0, true, false, false));
        Fx.sound(level, player.position(), SoundEvents.TRIDENT_THUNDER, 1.0F, 1.2F);
        Fx.sound(level, player.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.2F, 1.4F);
        Fx.screenFx(level, player.position(), 16.0, 1.0F, 10, Fx.argb(70, 220, 230, 255), 6);

        // 3D: воронка из полупрозрачных плит, каждая вращается со своей скоростью
        final Visual[] layers = new Visual[layerCount];
        for (int h = 0; h < layerCount; h++) {
            float size = 1.3F + h * 0.9F;
            layers[h] = Visual.block(level, h % 2 == 0 ? Blocks.WHITE_STAINED_GLASS : Blocks.LIGHT_GRAY_STAINED_GLASS,
                    player.position().add(0.0, 0.5 + h * 0.85, 0.0),
                    new Vector3f(size, 0.3F, size), new Quaternionf());
        }
        // 3D: мечи-спутники (настоящие предметы)
        final Visual[] swords = new Visual[swordCount];
        for (int k = 0; k < swordCount; k++) {
            swords[k] = Visual.item(level, new ItemStack(ModItems.STORM_SWORD.get()),
                    player.position().add(0.0, 1.3, 0.0), 1.8F, new Quaternionf());
        }

        TaskScheduler.repeat(duration, 1, i -> {
            if (i == duration - 1) {
                for (Visual v : layers) {
                    v.shrinkAndRemove(4);
                }
                for (Visual v : swords) {
                    v.shrinkAndRemove(4);
                }
                Fx.screenFx(level, player.position(), 16.0, 0.0F, 0, Fx.argb(60, 255, 255, 220), 6);
            }
            if (!player.isAlive() || player.level() != level) {
                return;
            }
            Vec3 c = player.position();
            player.fallDistance = 0.0F;

            // следуем за игроком каждый тик, анимируем вращение раз в 3 тика
            for (Visual v : layers) {
                v.setAnchor(c);
            }
            for (Visual v : swords) {
                v.setAnchor(c);
            }
            if (i % 3 == 0 && i < duration - 4) {
                for (int h = 0; h < layerCount; h++) {
                    float size = 1.3F + h * 0.9F;
                    float deg = (float) Math.toDegrees(i * 0.5 * (1.0 + 0.15 * h));
                    layers[h].animate(new Vec3(0.0, 0.5 + h * 0.85, 0.0), new Vector3f(size, 0.3F, size),
                            Visual.spin(deg, 0.0F, 1.0F, 0.0F), 3);
                }
            }
            if (i % 2 == 0 && i < duration - 4) {
                for (int k = 0; k < swordCount; k++) {
                    double theta = i * 0.45 + k * (Math.PI * 2.0 / swordCount);
                    Vec3 offset = new Vec3(Math.cos(theta) * 3.2, 1.2 + Math.sin(i * 0.3 + k) * 0.25, Math.sin(theta) * 3.2);
                    Quaternionf q = new Quaternionf().rotationY((float) -theta).rotateZ((float) Math.toRadians(-45.0));
                    swords[k].animate(offset, new Vector3f(1.8F, 1.8F, 1.8F), q, 2);
                }
            }

            // воронка из частиц: две спиральные руки, расширяющиеся вверх
            for (int h = 0; h < 10; h++) {
                double radius = 0.5 + h * 0.4;
                double angle = i * 0.55 + h * 0.8;
                double y = c.y + 0.1 + h * 0.45;
                for (int arm = 0; arm < 2; arm++) {
                    double a = angle + arm * Math.PI;
                    double x = c.x + Math.cos(a) * radius;
                    double z = c.z + Math.sin(a) * radius;
                    level.sendParticles(ParticleTypes.CLOUD, x, y, z, Fx.n(1), 0.05, 0.05, 0.05, 0.0);
                    if ((h + i) % 4 == 0) {
                        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, Fx.n(1), 0.1, 0.1, 0.1, 0.0);
                    }
                }
            }

            if (i % 15 == 0) {
                Fx.sound(level, c, SoundEvents.ENDER_DRAGON_FLAP, 0.8F, 1.6F);
            }
            if (i % 10 == 0) {
                Fx.shake(level, c, 12.0, 0.6F, 8);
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
                    Visual.lightning(level, c.add(0.0, 2.0, 0.0), e.position().add(0.0, e.getBbHeight() * 0.5, 0.0));
                    Fx.shake(level, e.position(), 20.0, 1.4F, 6);
                    Fx.magic(player, e, 9.0F);
                }
            }
        });
        return true;
    }

    /** Шаг молнии: мгновенный рывок на ~10 блоков вперёд, дуги молний по пути бьют врагов. */
    @Override
    protected boolean tertiary(ServerLevel level, Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        Vec3 dest = Fx.dashDestination(level, player, 10.0);
        if (dest == null) {
            return false;
        }
        Vec3 start = player.position();
        Vec3 delta = dest.subtract(start);

        // 3D: три дуги вдоль пути, молнии в начале и в конце, волны по земле
        int pieces = 3;
        for (int i = 0; i < pieces; i++) {
            Vec3 a = start.add(delta.scale((double) i / pieces)).add(0.0, 1.0, 0.0);
            Vec3 b = start.add(delta.scale((double) (i + 1) / pieces)).add(0.0, 1.0, 0.0);
            Visual.lightning(level, a, b);
        }
        spawnBolt(level, start);
        spawnBolt(level, dest);
        Visual.ringPulse(level, Blocks.YELLOW_STAINED_GLASS, start.add(0.0, 0.15, 0.0), 1.5F, 7.0F, 5);
        Visual.ringPulse(level, Blocks.YELLOW_STAINED_GLASS, dest.add(0.0, 0.15, 0.0), 1.5F, 7.0F, 5);

        // урон тем, кто стоял на пути
        AABB path = player.getBoundingBox().expandTowards(delta).inflate(1.5);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, path, t -> Fx.isValidTarget(player, t))) {
            Fx.magic(player, e, 8.0F);
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3));
            e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0));
            Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, e.position().add(0.0, e.getBbHeight() * 0.5, 0.0), 25, 0.4, 0.3);
        }

        Fx.sound(level, start, SoundEvents.LIGHTNING_BOLT_THUNDER, 1.2F, 1.4F);
        Fx.sound(level, dest, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.0F, 1.2F);
        Fx.sound(level, dest, SoundEvents.TRIDENT_THUNDER, 1.0F, 1.6F);
        Fx.screenFx(level, dest, 24.0, 1.6F, 8, Fx.argb(90, 255, 255, 230), 5);

        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 2));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20, 1));
        serverPlayer.connection.teleport(dest.x, dest.y, dest.z, player.getYRot(), player.getXRot());
        player.fallDistance = 0.0F;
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
    protected net.minecraft.core.particles.ParticleOptions flareMain() {
        return ParticleTypes.ELECTRIC_SPARK;
    }

    @Override
    protected net.minecraft.core.particles.ParticleOptions flareAccent() {
        return ParticleTypes.CLOUD;
    }

    @Override
    protected void onHit(ServerLevel level, LivingEntity target, LivingEntity attacker) {
        Vec3 c = target.position().add(0.0, target.getBbHeight() * 0.5, 0.0);
        Fx.particles(level, ParticleTypes.ELECTRIC_SPARK, c, 25, 0.4, 0.4);
        Fx.particles(level, ParticleTypes.CLOUD, c, 6, 0.3, 0.05);
        Fx.sound(level, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.4F, 1.8F);

        if (attacker instanceof Player player && level.random.nextFloat() < 0.2F) {
            spawnBolt(level, target.position());
            Visual.lightning(level, c.add(0.0, 3.0, 0.0), c);
            Fx.shake(level, c, 16.0, 1.2F, 6);
            Fx.magic(player, target, 5.0F);
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
        }
    }

    @Override
    protected void aura(ServerLevel level, Player player) {
        Vec3 h = Fx.handPos(player);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, h.x, h.y, h.z, Fx.n(2), 0.2, 0.3, 0.2, 0.2);
        if (level.random.nextInt(4) == 0) {
            level.sendParticles(ParticleTypes.CLOUD, h.x, h.y, h.z, Fx.n(1), 0.1, 0.1, 0.1, 0.01);
        }
    }

    /** В руке: небольшое ускорение. */
    @Override
    protected void heldPassive(ServerLevel level, Player player) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false, true));
    }
}
