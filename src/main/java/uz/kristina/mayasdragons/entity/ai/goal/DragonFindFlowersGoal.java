package uz.kristina.mayasdragons.entity.ai.goal;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import uz.kristina.mayasdragons.entity.DragonEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.sounds.SoundEvents;
import java.util.EnumSet;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;

public class DragonFindFlowersGoal extends Goal {

    private final DragonEntity dragon;

    private static final int SEARCH_RADIUS = 10;
    private BlockPos targetFlower;
    private static final int SEARCH_INTERVAL = 100;
    private static final int FLOWER_COOLDOWN = 20 * 15;
    private static final int MAX_OWNER_DISTANCE = 8;
    private static final int ADMIRING_TIME = 20 * 3;
    private static final double ARRIVAL_DISTANCE = 2.0D;

    private static final SoundEvent HAPPY_PURR =
            SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(
                            "minecraft", "entity.cat.purr"
                    )
            );

    private int nextSearchTick = 0;
    private int admireUntilTick = 0;
    private boolean purrPlayed = false;

    public DragonFindFlowersGoal(DragonEntity dragon) {
        this.dragon = dragon;

        this.setFlags(
                EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK)
        );
    }

    @Override
    public boolean canUse() {

        if (dragon.isFlying() || !dragon.onGround()) {
            return false;
        }

        if (dragon.tickCount < nextSearchTick) {
            return false;
        }

        nextSearchTick = dragon.tickCount + SEARCH_INTERVAL;

        this.targetFlower = findNearestFlower();

        return this.targetFlower != null;
    }

    @Override
    public void start() {
        dragon.getNavigation().moveTo(
                targetFlower.getX() + 0.5D,
                targetFlower.getY(),
                targetFlower.getZ() + 0.5D,
                1.0D
        );
    }

    @Override
    public boolean canContinueToUse() {

        if (targetFlower == null || dragon.isFlying()) {
            return false;
        }

        if (!dragon.level().getBlockState(targetFlower)
                .is(BlockTags.FLOWERS)) {
            return false;
        }

        if (admireUntilTick > 0) {
            return dragon.tickCount < admireUntilTick
                    && isNearFlower();
        }

        return isNearFlower()
                || !dragon.getNavigation().isDone();
    }

    private BlockPos findNearestFlower() {

        BlockPos origin = dragon.blockPosition();
        LivingEntity owner = dragon.getOwner();
        BlockPos nearestFlower = null;

        double nearestDistance = SEARCH_RADIUS * SEARCH_RADIUS;

        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-SEARCH_RADIUS, -SEARCH_RADIUS, -SEARCH_RADIUS),
                origin.offset(SEARCH_RADIUS, SEARCH_RADIUS, SEARCH_RADIUS)
        )) {
            if (owner != null && owner.blockPosition().distSqr(pos)
                    > MAX_OWNER_DISTANCE * MAX_OWNER_DISTANCE) {
                continue;
            }

            if (dragon.level().getBlockState(pos).is(BlockTags.FLOWERS)) {

                double distance = origin.distSqr(pos);

                if (distance <= nearestDistance) {
                    nearestDistance = distance;
                    nearestFlower = pos.immutable();
                }
            }
        }

        return nearestFlower;
    }

    @Override
    public void stop() {
        dragon.getNavigation().stop();
        dragon.setAdmiringFlower(false);
        targetFlower = null;
        admireUntilTick = 0;
        nextSearchTick = dragon.tickCount + FLOWER_COOLDOWN;
        purrPlayed = false;
    }


    private boolean isNearFlower() {

        if (targetFlower == null) {
            return false;
        }

        return dragon.distanceToSqr(
                targetFlower.getX() + 0.5D,
                targetFlower.getY(),
                targetFlower.getZ() + 0.5D
        ) <= ARRIVAL_DISTANCE * ARRIVAL_DISTANCE;
    }

    @Override
    public void tick() {

        if (isNearFlower() && admireUntilTick == 0) {

            dragon.getNavigation().stop();

            admireUntilTick = dragon.tickCount + ADMIRING_TIME;

            dragon.setAdmiringFlower(true);
            dragon.playSound(
                    SoundEvents.FOX_SNIFF,
                    0.7F,
                    0.85F
            );

            System.out.println("DRAGON ADMIRING FLOWER");
        }
        if (admireUntilTick > 0
                && !purrPlayed
                && dragon.tickCount >= admireUntilTick - 40) {

            purrPlayed = true;

            dragon.playSound(HAPPY_PURR, 0.6F, 0.65F);

            if (dragon.level() instanceof ServerLevel serverLevel) {

                serverLevel.sendParticles(
                        ParticleTypes.HEART,
                        dragon.getX(),
                        dragon.getY() + dragon.getBbHeight() + 0.3D,
                        dragon.getZ(),
                        3,
                        0.3D,
                        0.2D,
                        0.3D,
                        0.02D
                );
            }
        }
    }
}