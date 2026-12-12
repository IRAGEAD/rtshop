/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.resources.ResourceLocation
 *  org.jetbrains.annotations.Nullable
 */
package net.spell_engine.rpg_series.datagen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.spell_engine.api.datagen.SpellBuilder;
import net.spell_engine.api.render.LightEmission;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.api.spell.fx.Fx;
import net.spell_engine.api.spell.fx.ParticleGroupBuilder;
import net.spell_engine.api.spell.fx.PlayerAnimation;
import net.spell_engine.api.spell.fx.Sound;
import net.spell_engine.client.gui.SpellTooltip;
import net.spell_engine.fx.SpellEngineParticles;
import net.spell_engine.fx.SpellEngineSounds;
import org.jetbrains.annotations.Nullable;

public class WeaponSkills {
    public static String NAMESPACE = "rpg_series";
    public static final List<Entry> entries = new ArrayList<Entry>();
    public static final Entry WHIRLWIND = WeaponSkills.add(WeaponSkills.whirlwind());
    public static Entry CLEAVE = WeaponSkills.add(WeaponSkills.CLEAVE());
    public static Entry GROUND_SLAM = WeaponSkills.add(WeaponSkills.GROUND_SLAM());
    public static Entry SMASH = WeaponSkills.add(WeaponSkills.SMASH());
    public static Entry FLURRY = WeaponSkills.add(WeaponSkills.FLURRY());
    public static Entry SWIFT_STRIKES = WeaponSkills.add(WeaponSkills.SWIFT_STRIKES());
    public static Entry IMPALE = WeaponSkills.add(WeaponSkills.IMPALE());
    public static Entry FAN_OF_KNIVES = WeaponSkills.add(WeaponSkills.FAN_OF_KNIVES());
    public static Entry THRUST = WeaponSkills.add(WeaponSkills.THRUST());
    public static Entry SWIPE = WeaponSkills.add(WeaponSkills.SWIPE());

    private static Entry add(Entry entry) {
        entries.add(entry);
        return entry;
    }

    private static Entry whirlwind() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "whirlwind");
        String title = "Whirlwind";
        String description = "Hold to spin around, dealing {damage} damage per second, to nearby enemies.";
        Spell spell = SpellBuilder.createMeleeSpell();
        SpellBuilder.Casting.channel(spell, 8.0f, 20);
        spell.active.cast.movement_speed = 1.1f;
        spell.active.cast.animation = PlayerAnimation.of("spell_engine:two_handed_spin_static");
        spell.active.cast.animation_pitch = false;
        spell.active.cast.animation_spin = -18.0f;
        spell.active.cast.sound = Sound.withRandomness(SpellEngineSounds.WHIRLWIND.id(), 0.0f);
        spell.active.cast.particles = List.of(ParticleGroupBuilder.of(SpellEngineParticles.smoke_medium).batch(ParticleGroupBuilder.Batches.casting(1.0f, 0.2f).andThen(b -> b.speed(0.1f, 0.2f))), ParticleGroupBuilder.of("campfire_cosy_smoke").batch(ParticleGroupBuilder.Batches.casting(0.1f, 0.1f).andThen(b -> b.speed(0.01f, 0.1f))));
        spell.release.sound = new Sound(SpellEngineSounds.WEAPON_THROW.id());
        spell.release.visuals = Fx.Visuals.of(ParticleGroupBuilder.of(SpellEngineParticles.smoke_medium).batch(ParticleGroupBuilder.Batches.shockwave(25.0f, 0.15f, 1.0f)));
        spell.target.type = Spell.Target.Type.AREA;
        spell.target.area = new Spell.Target.Area();
        spell.target.area.vertical_range_multiplier = 0.25f;
        Spell.Impact damage = new Spell.Impact();
        damage.action = new Spell.Impact.Action();
        damage.action.type = Spell.Impact.Action.Type.DAMAGE;
        damage.action.damage = new Spell.Impact.Action.Damage();
        damage.action.damage.spell_power_coefficient = 1.2f;
        damage.action.damage.knockback = 0.8f;
        damage.visuals = Fx.Visuals.of(ParticleGroupBuilder.of("crit").batch(ParticleGroupBuilder.Batches.impact(30.0f, 0.7f).andThen(b -> b.speed(0.2f, 0.7f))));
        spell.impacts = List.of(damage);
        SpellBuilder.Cost.cooldown(spell, 30.0f);
        spell.cost.cooldown.proportional = true;
        spell.cost.exhaust = 0.5f;
        return new Entry(id, spell, title, description, null);
    }

    private static Entry CLEAVE() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "cleave");
        String title = "Cleave";
        String description = "Performs a spin attack, dealing {damage} damage to nearby enemies.";
        Spell spell = SpellBuilder.createMeleeSpell();
        SpellBuilder.Casting.instant(spell);
        spell.release.sound = new Sound(SpellEngineSounds.WEAPON_CLEAVE.id());
        spell.release.animation = PlayerAnimation.of("spell_engine:weapon_cleave");
        spell.active.cast.animation_pitch = false;
        spell.target.type = Spell.Target.Type.AREA;
        spell.target.area = new Spell.Target.Area();
        spell.target.area.distance_dropoff = Spell.Target.Area.DropoffCurve.NONE;
        spell.target.area.vertical_range_multiplier = 0.5f;
        spell.release.visuals = Fx.Visuals.of(ParticleGroupBuilder.of(SpellEngineParticles.area_swirl).scaleWith(Fx.ScaleWith.RANGE).attached().batch(ParticleGroupBuilder.Batches.placed(1.0f)), ParticleGroupBuilder.of(SpellEngineParticles.smoke_medium).batch(ParticleGroupBuilder.Batches.shockwave(25.0f, 0.15f, 1.0f)));
        spell.deliver.delay = 2;
        Spell.Impact damage = SpellBuilder.Impacts.damage(1.0f);
        spell.impacts = List.of(damage);
        SpellBuilder.Cost.cooldown(spell, 8.0f);
        spell.cost.cooldown.attempt_duration = 0.5f;
        return new Entry(id, spell, title, description, null);
    }

    private static Entry GROUND_SLAM() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "ground_slam");
        String title = "Ground Slam";
        String description = "Leaps into the air and slams into the ground, dealing {damage} damage to nearby enemies.";
        Spell spell = SpellBuilder.createMeleeSpell();
        SpellBuilder.Casting.cast(spell, 1.0f);
        spell.active.cast.animation = PlayerAnimation.of("spell_engine:weapon_slam_jump");
        spell.active.cast.animation_pitch = false;
        spell.active.cast.start_sound = new Sound(SpellEngineSounds.WEAPON_HAMMER_SWING.id());
        spell.release.animation = PlayerAnimation.of("spell_engine:weapon_slam_end");
        SpellBuilder.Target.aim(spell);
        spell.target.aim.required = false;
        spell.target.aim.reposition_vertically = -1.5f;
        spell.deliver.delay = 2;
        Spell.Impact damage = SpellBuilder.Impacts.damage(1.5f);
        spell.impacts = List.of(damage);
        spell.area_impact = new Spell.AreaImpact();
        spell.area_impact.radius = 3.0f;
        spell.area_impact.visuals = Fx.Visuals.of(ParticleGroupBuilder.of(SpellEngineParticles.smoke_medium).batch(ParticleGroupBuilder.Batches.shockwave(25.0f, 0.2f, 1.0f)), ParticleGroupBuilder.of(SpellEngineParticles.smoke_medium).batch(ParticleGroupBuilder.Batches.shockwave(25.0f, 0.3f, 2.0f)), ParticleGroupBuilder.of(SpellEngineParticles.smoke_medium).batch(ParticleGroupBuilder.Batches.shockwave(25.0f, 0.4f, 4.0f)));
        spell.area_impact.sound = new Sound(SpellEngineSounds.WEAPON_GROUND_SLAM.id());
        SpellBuilder.Cost.cooldown(spell, 12.0f);
        spell.cost.cooldown.attempt_duration = 0.5f;
        return new Entry(id, spell, title, description, null);
    }

    private static Entry SMASH() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "smash");
        String title = "Smash";
        String description = "Delivers a strike with powerful knockback, disabling shield and item usage of target.";
        Spell spell = SpellBuilder.createMeleeSpell();
        SpellBuilder.Casting.cast(spell, 0.5f);
        spell.active.cast.animation = PlayerAnimation.of("spell_engine:weapon_mace_uppercut_start");
        spell.active.cast.animation.speed = 1.5f;
        spell.active.cast.animation_pitch = false;
        spell.release.sound = new Sound(SpellEngineSounds.WEAPON_CLEAVE.id());
        SpellBuilder.Target.none(spell);
        Spell.Delivery.Melee.Attack cut_1 = new Spell.Delivery.Melee.Attack();
        cut_1.attack_speed_multiplier = 1.5f;
        cut_1.delay = 0.3f;
        cut_1.hitbox = new Spell.Delivery.Melee.HitBox();
        cut_1.hitbox.arc = 90.0f;
        cut_1.hitbox.height = 0.2f;
        cut_1.hitbox.roll = 15.0f;
        cut_1.animation = PlayerAnimation.of("spell_engine:weapon_mace_uppercut_end");
        SpellBuilder.Deliver.melee(spell, List.of(cut_1));
        Spell.Impact damage = SpellBuilder.Impacts.damage(0.0f, 3.0f);
        Spell.Impact disrupt = SpellBuilder.Impacts.disrupt(true, 2.0f);
        disrupt.sound = Sound.of(SpellEngineSounds.WEAPON_MACE_SMASH_IMPACT.id());
        spell.impacts = List.of(damage, disrupt);
        SpellBuilder.Cost.cooldown(spell, 10.0f);
        spell.cost.cooldown.attempt_duration = 1.0f;
        return new Entry(id, spell, title, description, null);
    }

    private static Entry FLURRY() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "flurry");
        String title = "Flurry";
        String description = "Hold to unleash a rapid series of strikes, while also gaining momentum.";
        Spell spell = SpellBuilder.createMeleeSpell();
        SpellBuilder.Casting.channel(spell, 1.25f, 3);
        spell.active.cast.animation = PlayerAnimation.of("spell_engine:weapon_flurry_2h_charge");
        spell.active.cast.animation.speed = 1.5f;
        spell.active.cast.animation_pitch = false;
        SpellBuilder.Target.none(spell);
        float momentum = 0.8f;
        Spell.Delivery.Melee.Attack cut_1 = new Spell.Delivery.Melee.Attack();
        cut_1.attack_speed_multiplier = 2.0f;
        cut_1.delay = 0.3f;
        cut_1.hitbox = new Spell.Delivery.Melee.HitBox();
        cut_1.hitbox.arc = 120.0f;
        cut_1.hitbox.height = 0.2f;
        cut_1.hitbox.roll = 45.0f;
        cut_1.forward_momentum = momentum;
        cut_1.animation = PlayerAnimation.of("spell_engine:weapon_flurry_2h_slash_1");
        cut_1.swing_sound = Sound.of(SpellEngineSounds.WEAPON_CLAYMORE_SWING.id());
        cut_1.impact_sound = Sound.of(SpellEngineSounds.WEAPON_CLAYMORE_IMPACT.id());
        cut_1.animation.speed = 0.8f;
        Spell.Delivery.Melee.Attack cut_2 = new Spell.Delivery.Melee.Attack();
        cut_2.attack_speed_multiplier = 2.0f;
        cut_2.delay = 0.3f;
        cut_2.hitbox = new Spell.Delivery.Melee.HitBox();
        cut_2.hitbox.arc = 120.0f;
        cut_2.hitbox.height = 0.2f;
        cut_2.hitbox.roll = -45.0f;
        cut_2.forward_momentum = momentum;
        cut_2.animation = PlayerAnimation.of("spell_engine:weapon_flurry_2h_slash_2");
        cut_2.swing_sound = Sound.of(SpellEngineSounds.WEAPON_CLAYMORE_SWING.id());
        cut_2.impact_sound = Sound.of(SpellEngineSounds.WEAPON_CLAYMORE_IMPACT.id());
        cut_2.animation.speed = 0.8f;
        SpellBuilder.Deliver.melee(spell, List.of(cut_1, cut_2));
        spell.impacts = List.of();
        SpellBuilder.Cost.cooldown(spell, 12.0f);
        spell.cost.cooldown.proportional = true;
        return new Entry(id, spell, title, description, null);
    }

    private static Entry SWIFT_STRIKES() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "swift_strikes");
        String title = "Swift Strikes";
        String description = "Unleash a rapid series of strikes.";
        Spell spell = SpellBuilder.createMeleeSpell();
        SpellBuilder.Casting.instant(spell);
        SpellBuilder.Target.none(spell);
        Spell.Delivery.Melee.Attack cut_1 = new Spell.Delivery.Melee.Attack();
        cut_1.attack_speed_multiplier = 2.0f;
        cut_1.delay = 0.3f;
        cut_1.hitbox = new Spell.Delivery.Melee.HitBox();
        cut_1.hitbox.arc = 90.0f;
        cut_1.hitbox.height = 0.2f;
        cut_1.hitbox.roll = 45.0f;
        cut_1.animation = PlayerAnimation.of("spell_engine:weapon_twinstrike_slash_1");
        cut_1.animation.speed = 1.0f;
        cut_1.swing_sound = Sound.of(SpellEngineSounds.WEAPON_SWORD_SWING.id());
        Spell.Delivery.Melee.Attack cut_2 = new Spell.Delivery.Melee.Attack();
        cut_2.attack_speed_multiplier = 2.0f;
        cut_2.delay = 0.3f;
        cut_2.hitbox = new Spell.Delivery.Melee.HitBox();
        cut_2.hitbox.arc = 90.0f;
        cut_2.hitbox.height = 0.2f;
        cut_2.hitbox.roll = -45.0f;
        cut_2.additional_strike_delay = 0.2f;
        cut_2.animation = PlayerAnimation.of("spell_engine:weapon_twinstrike_slash_2");
        cut_2.animation.speed = 1.0f;
        cut_2.swing_sound = Sound.of(SpellEngineSounds.WEAPON_SWORD_SWING.id());
        SpellBuilder.Deliver.melee(spell, List.of(cut_1, cut_2));
        spell.impacts = List.of();
        SpellBuilder.Cost.cooldown(spell, 8.0f);
        spell.cost.cooldown.attempt_duration = 1.0f;
        return new Entry(id, spell, title, description, null);
    }

    private static Entry IMPALE() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "impale");
        String title = "Impale";
        String description = "Throws your weapon forwards, dealing {damage} damage and powerful knockback. The longer the throw is charged, the harder it hits and the further it flies.";
        Spell spell = SpellBuilder.createMeleeSpell();
        spell.range_mechanic = null;
        spell.range = 16.0f;
        Spell.Active.Cast.Charge charge = SpellBuilder.Casting.charge(spell, 1.0f, Spell.Active.Cast.Charge.Curve.EASE_IN_QUART);
        charge.min_release_ratio = 0.2f;
        charge.output_scaling = 0.6f;
        charge.bonus.range_add = 16.0f;
        spell.active.cast.animation = PlayerAnimation.of("spell_engine:weapon_spearthrow_ready");
        spell.release.animation = PlayerAnimation.of("spell_engine:weapon_spearthrow_toss");
        spell.release.sound = Sound.of(SpellEngineSounds.WEAPON_SPEAR_THROW.id());
        spell.release.animation.speed = 1.5f;
        SpellBuilder.Target.aim(spell);
        spell.deliver.type = Spell.Delivery.Type.PROJECTILE;
        spell.deliver.projectile = WeaponSkills.thrown();
        spell.deliver.projectile.projectile.travel_sound = Sound.of(SpellEngineSounds.WEAPON_SPEAR_TRAVEL.id());
        spell.deliver.projectile.launch_properties.velocity = 1.5f;
        Spell.Impact damage = SpellBuilder.Impacts.damage(1.2f, 3.0f);
        damage.sound = Sound.of(SpellEngineSounds.WEAPON_SPEAR_STAB.id());
        spell.impacts = List.of(damage);
        SpellBuilder.Cost.cooldown(spell, 10.0f);
        return new Entry(id, spell, title, description, null);
    }

    private static Entry FAN_OF_KNIVES() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "fan_of_knives");
        String title = "Fan of Knives";
        String description = "Throws several of your blades in a cone, dealing {damage} damage, bouncing off terrain up to {bounce} times.";
        Spell spell = SpellBuilder.createMeleeSpell();
        spell.range_mechanic = null;
        spell.range = 15.0f;
        SpellBuilder.Casting.instant(spell);
        spell.release.animation = PlayerAnimation.of("spell_engine:weapon_dual_throw");
        spell.release.sound = Sound.of(SpellEngineSounds.WEAPON_DAGGER_THROW.id());
        SpellBuilder.Target.aim(spell);
        spell.deliver.type = Spell.Delivery.Type.PROJECTILE;
        spell.deliver.projectile = WeaponSkills.thrown();
        spell.deliver.projectile.launch_properties.velocity = 1.2f;
        spell.deliver.projectile.launch_properties.extra_launch_delay = 1;
        spell.deliver.projectile.launch_properties.extra_launch_count = 2;
        spell.deliver.projectile.direction_offsets = new Spell.Delivery.ShootProjectile.DirectionOffset[]{new Spell.Delivery.ShootProjectile.DirectionOffset(-15.0f, 0.0f), new Spell.Delivery.ShootProjectile.DirectionOffset(0.0f, 0.0f), new Spell.Delivery.ShootProjectile.DirectionOffset(15.0f, 0.0f), new Spell.Delivery.ShootProjectile.DirectionOffset(-30.0f, 0.0f), new Spell.Delivery.ShootProjectile.DirectionOffset(30.0f, 0.0f)};
        spell.deliver.projectile.projectile.perks.bounce = 1;
        Spell.Impact damage = SpellBuilder.Impacts.damage(0.8f, 0.5f);
        damage.sound = Sound.of(SpellEngineSounds.WEAPON_DAGGER_IMPACT.id());
        spell.impacts = List.of(damage);
        SpellBuilder.Cost.cooldown(spell, 8.0f);
        return new Entry(id, spell, title, description, null);
    }

    private static Entry THRUST() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "thrust");
        String title = "Thrust";
        String description = "Lunge forward with your weapon, striking all enemies along your path.";
        Spell spell = SpellBuilder.createMeleeSpell();
        SpellBuilder.Casting.cast(spell, 0.5f, "spell_engine:weapon_thrust_charge");
        spell.active.cast.start_sound = Sound.of(SpellEngineSounds.WEAPON_SHING_A.id());
        SpellBuilder.Target.none(spell);
        Spell.Delivery.Melee.Attack attack = new Spell.Delivery.Melee.Attack();
        attack.attack_speed_multiplier = 1.0f;
        attack.delay = 0.1f;
        attack.hitbox = new Spell.Delivery.Melee.HitBox();
        attack.hitbox.arc = 160.0f;
        attack.hitbox.height = 0.2f;
        attack.hitbox.width = 0.5f;
        attack.forward_momentum = 2.25f;
        attack.movement_slipperiness = 0.25f;
        attack.additional_strikes = 4;
        attack.additional_strike_delay = 0.15f;
        attack.additional_hits_on_same_target = false;
        attack.animation = PlayerAnimation.of("spell_engine:weapon_thrust_full");
        attack.animation.speed = 1.0f;
        attack.swing_sound = Sound.of(SpellEngineSounds.WEAPON_THRUST_LAUNCH.id());
        attack.impact_sound = Sound.of(SpellEngineSounds.WEAPON_SICKLE_IMPACT_LARGE.id());
        SpellBuilder.Deliver.melee(spell, List.of(attack));
        spell.deliver.melee.allow_airborne = false;
        SpellBuilder.Cost.cooldown(spell, 12.0f);
        return new Entry(id, spell, title, description, null);
    }

    private static Entry SWIPE() {
        ResourceLocation id = new ResourceLocation(NAMESPACE, "swipe");
        String title = "Swipe";
        String description = "Slide forward with your weapon, striking all enemies along your path.";
        Spell spell = SpellBuilder.createMeleeSpell();
        SpellBuilder.Casting.instant(spell);
        SpellBuilder.Target.none(spell);
        Spell.Delivery.Melee.Attack attack = new Spell.Delivery.Melee.Attack();
        attack.attack_speed_multiplier = 1.0f;
        attack.delay = 0.3f;
        attack.hitbox = new Spell.Delivery.Melee.HitBox();
        attack.hitbox.arc = 160.0f;
        attack.hitbox.length = 0.5f;
        attack.hitbox.height = 0.2f;
        attack.forward_momentum = 1.75f;
        attack.movement_slipperiness = 0.3f;
        attack.delay = 0.1f;
        attack.additional_strikes = 4;
        attack.additional_strike_delay = 0.15f;
        attack.additional_hits_on_same_target = false;
        attack.animation = PlayerAnimation.of("spell_engine:weapon_slash_uncross_swipe");
        attack.animation.speed = 1.0f;
        attack.swing_sound = Sound.of(SpellEngineSounds.WEAPON_SWIPE_LAUNCH.id());
        attack.impact_sound = Sound.of(SpellEngineSounds.WEAPON_SICKLE_IMPACT_SMALL.id());
        SpellBuilder.Deliver.melee(spell, List.of(attack));
        spell.deliver.melee.allow_airborne = false;
        spell.impacts = List.of();
        SpellBuilder.Cost.cooldown(spell, 8.0f);
        return new Entry(id, spell, title, description, null);
    }

    private static Spell.Delivery.ShootProjectile thrown() {
        Spell.Delivery.ShootProjectile projectile = new Spell.Delivery.ShootProjectile();
        Spell.ProjectileData projectileData = new Spell.ProjectileData();
        projectileData.homing_angle = 0.0f;
        projectileData.perks.bounce = 0;
        projectileData.client_data = new Spell.ProjectileData.Client();
        Spell.ProjectileModelComposite.Model model = SpellBuilder.ProjectileModels.heldItem();
        model.fx.light_emission = LightEmission.NONE;
        model.rotate_degrees_per_tick = 0.0f;
        model.rotate_degrees_offset = -135.0f;
        model.orientation = Spell.ProjectileModelComposite.Orientation.ALONG_MOTION;
        projectileData.client_data.composite_model = SpellBuilder.ProjectileModels.composite(model);
        projectileData.travel_sound_interval = 8;
        projectile.projectile = projectileData;
        return projectile;
    }

    public record Entry(ResourceLocation id, Spell spell, String title, String description, @Nullable SpellTooltip.DescriptionMutator mutator) {
    }
}

